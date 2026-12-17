"""Lunna V3 sandbox-only gateway. No bank API keys, no real payment processing."""
import hashlib, hmac, json, re, secrets, sqlite3, time
from contextlib import contextmanager
from pathlib import Path

SCOPES = frozenset({'orders:read','orders:write','sandbox:simulate','events:read'})
ORDER_RE = re.compile(r'[A-Za-z0-9_-]{1,64}\Z')
class Problem(Exception):
    def __init__(self, status, code):
        self.status, self.code = status, code
        super().__init__(code)

def digest(text): return hashlib.sha256(text.encode()).hexdigest()
def canonical(obj): return json.dumps(obj, ensure_ascii=False, sort_keys=True, separators=(',', ':'))
def token(): return secrets.token_urlsafe(32)
def required(obj, required, optional=()):
    if not isinstance(obj,dict) or not set(required)<=obj.keys() or not obj.keys()<=set(required)|set(optional):
        raise Problem(422,'invalid_fields')

def verify_event(secret, payload, signature):
    if not isinstance(signature,str): return False
    expected = hmac.new(secret.encode(), canonical(payload).encode(), hashlib.sha256).hexdigest()
    return hmac.compare_digest(expected, signature)

class Gateway:
    def __init__(self, path, clock=time.time):
        self.path = Path(path).resolve(); self.clock=clock
        self.path.parent.mkdir(parents=True,exist_ok=True)
        with self.db() as c:
            c.executescript('''CREATE TABLE IF NOT EXISTS merchants(id TEXT PRIMARY KEY, signing_secret TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS keys(hash TEXT PRIMARY KEY, merchant TEXT NOT NULL REFERENCES merchants(id), scopes TEXT NOT NULL, revoked INTEGER NOT NULL DEFAULT 0);
            CREATE TABLE IF NOT EXISTS orders(id TEXT PRIMARY KEY, merchant TEXT NOT NULL REFERENCES merchants(id), external_id TEXT NOT NULL, amount INTEGER NOT NULL, created INTEGER NOT NULL, expires INTEGER NOT NULL, status TEXT NOT NULL CHECK(status IN ('PENDING','SIMULATED_SUCCESS','EXPIRED','CANCELLED')), public_token TEXT NOT NULL UNIQUE, UNIQUE(merchant,external_id));
            CREATE TABLE IF NOT EXISTS events(seq INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT NOT NULL UNIQUE, merchant TEXT NOT NULL REFERENCES merchants(id), payload TEXT NOT NULL, signature TEXT NOT NULL);
            CREATE INDEX IF NOT EXISTS event_merchant_seq ON events(merchant,seq);
            CREATE INDEX IF NOT EXISTS order_merchant_created ON orders(merchant,created);''')
    @contextmanager
    def db(self, write=False):
        c=sqlite3.connect(self.path,timeout=10,isolation_level=None); c.row_factory=sqlite3.Row
        try:
            c.execute('PRAGMA foreign_keys=ON')
            if write: c.execute('BEGIN IMMEDIATE')
            yield c
            if write: c.commit()
        except BaseException:
            if write: c.rollback()
            raise
        finally: c.close()
    def create_merchant(self, merchant):
        if not ORDER_RE.fullmatch(merchant): raise Problem(422,'invalid_merchant')
        secret=token()
        with self.db(True) as c:
            try: c.execute('INSERT INTO merchants VALUES(?,?)',(merchant,secret))
            except sqlite3.IntegrityError: raise Problem(409,'merchant_exists') from None
        return secret
    def issue_key(self, merchant, scopes):
        scopes=set(scopes)
        if not scopes or not scopes<=SCOPES: raise Problem(422,'invalid_scopes')
        key='lunna_sandbox_'+token()
        with self.db(True) as c:
            if not c.execute('SELECT 1 FROM merchants WHERE id=?',(merchant,)).fetchone(): raise Problem(404,'merchant_not_found')
            c.execute('INSERT INTO keys(hash,merchant,scopes) VALUES(?,?,?)',(digest(key),merchant,canonical(sorted(scopes))))
        return key
    def revoke_key(self, key):
        with self.db(True) as c: return c.execute('UPDATE keys SET revoked=1 WHERE hash=? AND revoked=0',(digest(key),)).rowcount==1
    def authorize(self,key,scope):
        if not key or len(key)>128 or not key.startswith('lunna_sandbox_'): raise Problem(401,'unauthorized')
        with self.db() as c: row=c.execute('SELECT merchant,scopes FROM keys WHERE hash=? AND revoked=0',(digest(key),)).fetchone()
        if not row: raise Problem(401,'unauthorized')
        if scope not in json.loads(row['scopes']): raise Problem(403,'forbidden')
        return row['merchant']
    @staticmethod
    def view(row, public=False):
        data={k:row[k] for k in ('id','external_id','amount','created','expires','status')}
        data.update(mode='sandbox',currency='VND',verified=False)
        if not public: data['checkoutPath']='/checkout/'+row['public_token']
        return data
    def event(self,c,row,kind):
        obj={'id':secrets.token_hex(16),'type':kind,'mode':'sandbox','timestamp':int(self.clock()),'order':self.view(row,True)}
        secret=c.execute('SELECT signing_secret FROM merchants WHERE id=?',(row['merchant'],)).fetchone()[0]
        data=canonical(obj); sig=hmac.new(secret.encode(),data.encode(),hashlib.sha256).hexdigest()
        c.execute('INSERT INTO events(id,merchant,payload,signature) VALUES(?,?,?,?)',(obj['id'],row['merchant'],data,sig))
    def expire(self,c,merchant):
        rows=c.execute("SELECT * FROM orders WHERE merchant=? AND status='PENDING' AND expires<=?",(merchant,int(self.clock()))).fetchall()
        for row in rows:
            c.execute("UPDATE orders SET status='EXPIRED' WHERE id=?",(row['id'],))
            self.event(c,c.execute('SELECT * FROM orders WHERE id=?',(row['id'],)).fetchone(),'sandbox.order.expired')
    def create(self,merchant,data):
        required(data,('orderId','amount'),('expiresIn','mode'))
        if data.get('mode','sandbox')!='sandbox': raise Problem(422,'live_not_supported')
        external=data['orderId']; amount=data['amount']; duration=data.get('expiresIn',600)
        if not isinstance(external,str) or not ORDER_RE.fullmatch(external): raise Problem(422,'invalid_order_id')
        if type(amount) is not int or not 1000<=amount<=100_000_000: raise Problem(422,'invalid_amount')
        if type(duration) is not int or not 60<=duration<=3600: raise Problem(422,'invalid_expiry')
        with self.db(True) as c:
            self.expire(c,merchant)
            old=c.execute('SELECT * FROM orders WHERE merchant=? AND external_id=?',(merchant,external)).fetchone()
            if old:
                if old['amount']!=amount or old['expires']-old['created']!=duration: raise Problem(409,'idempotency_conflict')
                return self.view(old),False
            now=int(self.clock()); oid=secrets.token_hex(16)
            c.execute('INSERT INTO orders VALUES(?,?,?,?,?,?,?,?)',(oid,merchant,external,amount,now,now+duration,'PENDING',token()))
            row=c.execute('SELECT * FROM orders WHERE id=?',(oid,)).fetchone();self.event(c,row,'sandbox.order.created')
            return self.view(row),True
    def get(self,merchant,oid):
        with self.db(True) as c:
            self.expire(c,merchant); row=c.execute('SELECT * FROM orders WHERE merchant=? AND id=?',(merchant,oid)).fetchone()
            if not row: raise Problem(404,'order_not_found')
            return self.view(row)
    def public(self,public_token):
        with self.db(True) as c:
            row=c.execute('SELECT * FROM orders WHERE public_token=?',(public_token,)).fetchone()
            if not row: raise Problem(404,'order_not_found')
            self.expire(c,row['merchant']); return self.view(c.execute('SELECT * FROM orders WHERE id=?',(row['id'],)).fetchone(),True)
    def change(self,merchant,oid,action):
        states={'simulate':('SIMULATED_SUCCESS','sandbox.order.simulated'),'cancel':('CANCELLED','sandbox.order.cancelled')}
        if action not in states: raise Problem(404,'not_found')
        state,kind=states[action]
        # Commit expiry before checking terminal state; never roll back expiry events on 409.
        with self.db(True) as c: self.expire(c,merchant)
        with self.db(True) as c:
            row=c.execute('SELECT * FROM orders WHERE merchant=? AND id=?',(merchant,oid)).fetchone()
            if not row: raise Problem(404,'order_not_found')
            if row['status']==state: return self.view(row)
            if row['status']!='PENDING': raise Problem(409,'terminal_order')
            if row['expires']<=int(self.clock()): raise Problem(409,'expired_order')
            c.execute('UPDATE orders SET status=? WHERE id=?',(state,oid)); row=c.execute('SELECT * FROM orders WHERE id=?',(oid,)).fetchone();self.event(c,row,kind)
            return self.view(row)
    def orders(self,merchant,limit=50,offset=0):
        with self.db(True) as c:
            self.expire(c,merchant)
            return [self.view(r) for r in c.execute('SELECT * FROM orders WHERE merchant=? ORDER BY created DESC,id DESC LIMIT ? OFFSET ?',(merchant,limit,offset))]
    def events(self,merchant,after=0,limit=50):
        with self.db(True) as c:
            self.expire(c,merchant)
            return [{'sequence':r['seq'],'payload':json.loads(r['payload']),'signature':r['signature']} for r in c.execute('SELECT * FROM events WHERE merchant=? AND seq>? ORDER BY seq LIMIT ?',(merchant,after,limit))]
