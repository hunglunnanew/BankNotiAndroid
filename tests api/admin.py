"""Local sandbox administration. Separate administrator credential, no bank data."""
import json, secrets, sqlite3, time, threading, hmac
from pathlib import Path
from contextlib import closing
from gateway import Problem, SCOPES, digest, required, ORDER_RE, canonical
from webhook import Dispatcher

STATES = ('PENDING','SIMULATED_SUCCESS','CANCELLED','EXPIRED')
class Admin:
    def __init__(self,gateway):
        self.g=gateway
        with self.g.db(True) as c:
            c.executescript('''CREATE TABLE IF NOT EXISTS sandbox_admin(id INTEGER PRIMARY KEY CHECK(id=1), hash TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS sandbox_audit(id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER NOT NULL, action TEXT NOT NULL, target TEXT NOT NULL);
            CREATE TABLE IF NOT EXISTS sandbox_webhook_settings(merchant TEXT PRIMARY KEY REFERENCES merchants(id), port INTEGER NOT NULL, enabled INTEGER NOT NULL);''')
    def audit(self,c,action,target):
        c.execute('INSERT INTO sandbox_audit(time,action,target) VALUES(?,?,?)',(int(self.g.clock()),action,target))
    def rotate(self):
        key='lunna_admin_'+secrets.token_urlsafe(32)
        with self.g.db(True) as c:
            c.execute('INSERT INTO sandbox_admin VALUES(1,?) ON CONFLICT(id) DO UPDATE SET hash=excluded.hash',(digest(key),))
            self.audit(c,'admin.rotate','local')
        return key
    def configured(self):
        with self.g.db() as c: return bool(c.execute('SELECT 1 FROM sandbox_admin').fetchone())
    def authorize(self,key):
        if not isinstance(key,str) or not key.startswith('lunna_admin_') or len(key)>128: raise Problem(401,'admin_unauthorized')
        with self.g.db() as c: row=c.execute('SELECT hash FROM sandbox_admin WHERE id=1').fetchone()
        if not row or not hmac.compare_digest(row[0],digest(key)): raise Problem(401,'admin_unauthorized')
    def merchants(self):
        with self.g.db() as c:
            return [dict(r) for r in c.execute('''SELECT m.id, (SELECT count(*) FROM orders o WHERE o.merchant=m.id) AS orders,
              (SELECT count(*) FROM keys k WHERE k.merchant=m.id AND k.revoked=0) AS activeKeys FROM merchants m ORDER BY m.id''')]
    def create_merchant(self,data):
        required(data,('name',)); name=data['name']
        if not isinstance(name,str) or not ORDER_RE.fullmatch(name): raise Problem(422,'invalid_merchant')
        secret=self.g.create_merchant(name)
        with self.g.db(True) as c:self.audit(c,'merchant.create',name)
        return {'id':name,'signingSecret':secret}
    def keys(self):
        with self.g.db() as c:return [{'id':r['hash'],'merchant':r['merchant'],'scopes':json.loads(r['scopes']),'revoked':bool(r['revoked'])} for r in c.execute('SELECT hash,merchant,scopes,revoked FROM keys ORDER BY merchant,hash')]
    def issue(self,data):
        required(data,('merchant','scopes')); name=data['merchant']; scopes=data['scopes']
        if not isinstance(name,str) or not ORDER_RE.fullmatch(name) or not isinstance(scopes,list) or any(not isinstance(s,str) for s in scopes): raise Problem(422,'invalid_fields')
        key=self.g.issue_key(name,scopes)
        with self.g.db(True) as c:self.audit(c,'key.issue',name)
        return {'key':key,'merchant':name,'scopes':sorted(set(scopes))}
    def revoke(self,data):
        required(data,('id',)); kid=data['id']
        if not isinstance(kid,str) or len(kid)!=64 or any(x not in '0123456789abcdef' for x in kid): raise Problem(422,'invalid_key_id')
        with self.g.db(True) as c:
            row=c.execute('SELECT merchant FROM keys WHERE hash=?',(kid,)).fetchone()
            if not row: raise Problem(404,'key_not_found')
            changed=c.execute('UPDATE keys SET revoked=1 WHERE hash=? AND revoked=0',(kid,)).rowcount
            if changed:self.audit(c,'key.revoke',row[0])
        return {'revoked':True,'changed':bool(changed)}
    def expire_all(self,c):
        for row in c.execute('SELECT id FROM merchants').fetchall():self.g.expire(c,row[0])
    def stats(self):
        with self.g.db(True) as c:
            self.expire_all(c)
            groups=[dict(r) for r in c.execute('SELECT status,count(*) AS count,coalesce(sum(amount),0) AS amount FROM orders GROUP BY status')]
            return {'mode':'sandbox','verified':False,'merchants':c.execute('SELECT count(*) FROM merchants').fetchone()[0], 'keys':c.execute('SELECT count(*) FROM keys WHERE revoked=0').fetchone()[0], 'events':c.execute('SELECT count(*) FROM events').fetchone()[0], 'orders':groups}
    def orders(self,merchant='',state='',search='',limit=50,offset=0):
        if state and state not in STATES:raise Problem(422,'invalid_status')
        if len(search)>64 or len(merchant)>64:raise Problem(422,'invalid_query')
        where=[]; args=[]
        for col,val in [('merchant',merchant),('status',state)]:
            if val:where.append(col+'=?');args.append(val)
        if search:where.append('instr(lower(external_id),lower(?))>0');args.append(search)
        clause=' WHERE '+' AND '.join(where) if where else ''
        with self.g.db(True) as c:
            self.expire_all(c)
            total=c.execute('SELECT count(*) FROM orders'+clause,args).fetchone()[0]
            rows=c.execute('SELECT * FROM orders'+clause+' ORDER BY created DESC,id DESC LIMIT ? OFFSET ?',args+[limit,offset]).fetchall()
            return {'total':total,'data':[dict(self.g.view(r),merchant=r['merchant']) for r in rows]}
    def webhooks(self):
        with self.g.db() as c:
            has_cursor=c.execute("SELECT 1 FROM sqlite_master WHERE type='table' AND name='sandbox_webhook_cursor'").fetchone()
            out=[]
            for r in c.execute('SELECT * FROM sandbox_webhook_settings ORDER BY merchant'):
                item=dict(r);item['enabled']=bool(item['enabled']); item['cursor']=0
                if has_cursor:
                    v=c.execute('SELECT sequence FROM sandbox_webhook_cursor WHERE merchant=? AND port=?',(r['merchant'],r['port'])).fetchone()
                    if v:item['cursor']=v[0]
                item['pending']=c.execute('SELECT count(*) FROM events WHERE merchant=? AND seq>?',(r['merchant'],item['cursor'])).fetchone()[0]
                out.append(item)
            return out
    def configure_webhook(self,data):
        required(data,('merchant','port','enabled')); m,p,e=data['merchant'],data['port'],data['enabled']
        if not isinstance(m,str) or not ORDER_RE.fullmatch(m) or type(p) is not int or not 1024<=p<=65535 or type(e) is not bool:raise Problem(422,'invalid_local_webhook')
        with self.g.db(True) as c:
            if not c.execute('SELECT 1 FROM merchants WHERE id=?',(m,)).fetchone():raise Problem(404,'merchant_not_found')
            c.execute('INSERT INTO sandbox_webhook_settings VALUES(?,?,?) ON CONFLICT(merchant) DO UPDATE SET port=excluded.port,enabled=excluded.enabled',(m,p,int(e)))
            self.audit(c,'webhook.configure',m)
        return {'merchant':m,'port':p,'enabled':e,'destination':f'http://127.0.0.1:{p}/webhook/sandbox'}
    def events(self,merchant,after=0,limit=50):
        if not isinstance(merchant,str) or not ORDER_RE.fullmatch(merchant):raise Problem(422,'invalid_merchant')
        # Signatures are not needed for the dashboard; keep event IDs and status only.
        return [{ 'sequence':r['sequence'], 'event':r['payload']['type'], 'timestamp':r['payload']['timestamp'], 'order':r['payload']['order']['external_id']} for r in self.g.events(merchant,after,limit)]
    def audit_rows(self):
        with self.g.db() as c:return [dict(r) for r in c.execute('SELECT * FROM sandbox_audit ORDER BY id DESC LIMIT 100')]
    def backup(self):
        # Backup stays in the ignored data directory. It contains sandbox secrets.
        dest=self.g.path.parent / ('sandbox-backup-'+secrets.token_hex(8)+'.sqlite3')
        try:
            with self.g.db() as source, closing(sqlite3.connect(dest)) as target:source.backup(target)
            with self.g.db(True) as c:self.audit(c,'backup.create',dest.name)
            return {'file':dest.name}
        except BaseException:
            dest.unlink(missing_ok=True);raise

class LocalDelivery:
    def __init__(self,admin):self.admin=admin;self.stop=threading.Event();self.thread=None;self.next={}
    def cycle(self):
        for item in self.admin.webhooks():
            if self.stop.is_set():break
            if not item['enabled']:continue
            tag=(item['merchant'],item['port']); due,delay=self.next.get(tag,(0,1))
            if time.monotonic()<due:continue
            try:_,ok=Dispatcher(self.admin.g,*tag).step(limit=1)
            except (Problem,sqlite3.Error,OSError):ok=False
            delay=1 if ok else min(delay*2,60);self.next[tag]=(time.monotonic()+delay,delay)
    def start(self):
        def run():
            while not self.stop.is_set():
                try:self.cycle()
                except (sqlite3.Error,OSError):pass
                self.stop.wait(1)
        self.thread=threading.Thread(target=run,daemon=True,name='sandbox-webhook');self.thread.start()
    def close(self):
        self.stop.set()
        if self.thread:self.thread.join(timeout=8)
