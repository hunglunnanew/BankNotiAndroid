"""Deliver signed sandbox events only to a local test receiver. At-least-once delivery."""
import argparse
import http.client
import json
import time
from pathlib import Path
from gateway import Gateway, Problem

class Dispatcher:
    def __init__(self, gateway, merchant, port):
        if type(port) is not int or not 1024 <= port <= 65535:
            raise ValueError('invalid local port')
        self.g, self.merchant, self.port = gateway, merchant, port
        with self.g.db(True) as c:
            if not c.execute('SELECT 1 FROM merchants WHERE id=?', (merchant,)).fetchone():
                raise Problem(404, 'merchant_not_found')
            c.execute('''CREATE TABLE IF NOT EXISTS sandbox_webhook_cursor (
                merchant TEXT NOT NULL REFERENCES merchants(id), port INTEGER NOT NULL,
                sequence INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (merchant, port))''')
            c.execute('INSERT OR IGNORE INTO sandbox_webhook_cursor(merchant,port) VALUES(?,?)', (merchant,port))

    def cursor(self):
        with self.g.db() as c:
            return c.execute('SELECT sequence FROM sandbox_webhook_cursor WHERE merchant=? AND port=?', (self.merchant,self.port)).fetchone()[0]

    def send(self, event):
        # No URL supplied by web clients, redirects, proxy, DNS, or remote destinations.
        body=json.dumps(event['payload'],ensure_ascii=False,sort_keys=True,separators=(',', ':')).encode('utf-8')
        conn=http.client.HTTPConnection('127.0.0.1', self.port, timeout=3)
        try:
            conn.request('POST','/webhook/sandbox',body,{
                'Content-Type':'application/json', 'X-Lunna-Signature':event['signature'],
                'X-Lunna-Event-ID':event['payload']['id'], 'X-Lunna-Mode':'sandbox'})
            with conn.getresponse() as res:
                return 200 <= res.status < 300
        except (OSError,http.client.HTTPException):
            return False
        finally:
            conn.close()

    def step(self, limit=50):
        """Advance durable cursor after acknowledgement; stop at first failed event."""
        delivered=0
        for event in self.g.events(self.merchant,after=self.cursor(),limit=limit):
            if not self.send(event):
                return delivered,False
            with self.g.db(True) as c:
                c.execute('UPDATE sandbox_webhook_cursor SET sequence=MAX(sequence,?) WHERE merchant=? AND port=?', (event['sequence'],self.merchant,self.port))
            delivered+=1
        return delivered,True

    def run(self):
        delay=1
        while True:
            _,ok=self.step()
            delay=1 if ok else min(delay*2,60)
            time.sleep(delay)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('merchant');p.add_argument('--port',type=int,default=8768)
    p.add_argument('--db',default=str(Path(__file__).resolve().parent/'data'/'sandbox.sqlite3'))
    a=p.parse_args();db=Path(a.db).resolve()
    if not db.name.startswith('sandbox') or db.suffix!='.sqlite3': p.error('sandbox database required')
    if not db.is_file(): p.error('create sandbox merchant first')
    try:
        d=Dispatcher(Gateway(db),a.merchant,a.port)
        print('Sandbox delivery to http://127.0.0.1:%d/webhook/sandbox' % a.port,flush=True)
        d.run()
    except KeyboardInterrupt: pass
    except (Problem,ValueError) as e: p.exit(1,str(e)+'\n')
if __name__=='__main__': main()
