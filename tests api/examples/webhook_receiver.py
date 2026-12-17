"""Local demo receiver: validates sandbox HMAC and persists event IDs, never fulfils orders."""
import argparse,getpass,json,sqlite3,sys
from pathlib import Path
from contextlib import closing
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from gateway import verify_event

def make_receiver(secret,db,port=8768):
    db=Path(db);db.parent.mkdir(parents=True,exist_ok=True)
    with closing(sqlite3.connect(db)) as c, c:
        c.execute('CREATE TABLE IF NOT EXISTS received(id TEXT PRIMARY KEY)')
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args): pass
        def setup(self):
            super().setup()
            self.connection.settimeout(3)
        def do_POST(self):
            status=400
            try:
                if self.path!='/webhook/sandbox' or self.headers.get('X-Lunna-Mode')!='sandbox':
                    status=404
                else:
                    n=int(self.headers.get('Content-Length','0'))
                    if not 0<n<=8192 or self.headers.get('Transfer-Encoding'): raise ValueError()
                    event=json.loads(self.rfile.read(n))
                    if not isinstance(event,dict) or not verify_event(secret,event,self.headers.get('X-Lunna-Signature')):
                        status=401
                    elif (event.get('mode')!='sandbox' or not isinstance(event.get('order'),dict)
                          or event['order'].get('verified') is not False or event['order'].get('mode')!='sandbox'
                          or event['order'].get('status') not in ('PENDING','SIMULATED_SUCCESS','CANCELLED','EXPIRED')
                          or not isinstance(event.get('id'),str) or event['id']!=self.headers.get('X-Lunna-Event-ID')):
                        status=422
                    else:
                        with closing(sqlite3.connect(db)) as c, c:
                            changed=c.execute('INSERT OR IGNORE INTO received(id) VALUES(?)',(event['id'],)).rowcount
                        if changed: print('Received sandbox event:',event.get('type'),flush=True)
                        status=204
            except (ValueError,TypeError,OSError): pass
            except sqlite3.Error: status=503
            self.send_response(status);self.send_header('Content-Length','0');self.end_headers()
    class ReceiverServer(ThreadingHTTPServer):
        # Wait for active request handlers before removing temporary SQLite files.
        daemon_threads = False
        block_on_close = True
    return ReceiverServer(('127.0.0.1',port),Handler)

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--port',type=int,default=8768)
    p.add_argument('--db',default=str(Path(__file__).resolve().parents[1]/'data'/'sandbox-receiver.sqlite3'))
    a=p.parse_args();db=Path(a.db).resolve()
    if not db.name.startswith('sandbox') or db.suffix!='.sqlite3' or not 1024<=a.port<=65535: p.error('sandbox database and local port required')
    secret=getpass.getpass('Sandbox signing secret: ')
    if len(secret)<32: p.error('invalid sandbox secret')
    with make_receiver(secret,db,a.port) as s:
        print('Sandbox receiver listening on loopback',flush=True)
        try:s.serve_forever()
        except KeyboardInterrupt:pass
if __name__=='__main__':main()
