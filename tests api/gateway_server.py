"""Loopback-only HTTP interface for Lunna sandbox."""
import argparse, getpass, json, os, re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit, parse_qs
from gateway import Gateway, Problem
from admin import Admin, LocalDelivery
ROOT=Path(__file__).resolve().parent
FILES={'/':('index.html','text/html; charset=utf-8'),'/app.js':('app.js','application/javascript; charset=utf-8'),'/style.css':('style.css','text/css; charset=utf-8'),'/admin':('admin.html','text/html; charset=utf-8'),'/admin.js':('admin.js','application/javascript; charset=utf-8'),'/admin.css':('admin.css','text/css; charset=utf-8')}

def number(q,name,default,low,high):
    try: value=int(q.get(name,[str(default)])[0])
    except ValueError: raise Problem(422,'invalid_query') from None
    if not low<=value<=high: raise Problem(422,'invalid_query')
    return value

def make_server(gateway,port=8766):
    admin=Admin(gateway)
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args): pass
        def setup(self):
            super().setup(); self.connection.settimeout(10)
        def send(self,status,data,mime='application/json; charset=utf-8'):
            if not isinstance(data,bytes): data=json.dumps(data,ensure_ascii=False).encode()
            try:
                self.send_response(status);self.send_header('Content-Type',mime);self.send_header('Content-Length',str(len(data)))
                for k,v in {'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer','X-Frame-Options':'DENY','Content-Security-Policy':"default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'"}.items(): self.send_header(k,v)
                self.end_headers(); self.wfile.write(data)
            except (BrokenPipeError,ConnectionResetError,ConnectionAbortedError): pass
        def body(self):
            try: n=int(self.headers.get('Content-Length','0'))
            except ValueError: raise Problem(400,'bad_length') from None
            if not 0<n<=8192 or self.headers.get('Transfer-Encoding'): raise Problem(400,'bad_length')
            if self.headers.get('Content-Type','').split(';')[0].strip().lower()!='application/json': raise Problem(415,'content_type')
            try: return json.loads(self.rfile.read(n))
            except (ValueError,UnicodeError): raise Problem(400,'bad_json') from None
        def route(self,method):
            p=urlsplit(self.path); path=p.path; q=parse_qs(p.query)
            port=self.server.server_address[1]; hosts={f'127.0.0.1:{port}',f'localhost:{port}'}
            if self.headers.get('Host') not in hosts: raise Problem(403,'host_forbidden')
            origin=self.headers.get('Origin')
            if origin and origin not in {'http://'+host for host in hosts}: raise Problem(403,'origin_forbidden')
            if method=='GET' and (path in FILES or re.fullmatch(r'/checkout/[A-Za-z0-9_-]{43}',path)):
                f,m=FILES.get(path,FILES['/']);return self.send(200,(ROOT/'static'/f).read_bytes(),m)
            if method=='GET' and path=='/api/v3/health': return self.send(200,{'status':'ok','version':'3.1.0-sandbox','mode':'sandbox','liveEnabled':False})
            if path.startswith('/api/v3/admin/'):
                action=path.removeprefix('/api/v3/admin/')
                admin.authorize(self.headers.get('X-Lunna-Admin',''))
                if method=='GET':
                    if action=='stats': return self.send(200,admin.stats())
                    if action=='merchants': return self.send(200,{'data':admin.merchants()})
                    if action=='keys': return self.send(200,{'data':admin.keys()})
                    if action=='orders': return self.send(200,admin.orders(q.get('merchant',[''])[0],q.get('status',[''])[0],q.get('search',[''])[0],number(q,'limit',50,1,200),number(q,'offset',0,0,100000)))
                    if action=='webhooks': return self.send(200,{'data':admin.webhooks()})
                    if action=='events': return self.send(200,{'data':admin.events(q.get('merchant',[''])[0],number(q,'after',0,0,2**63-1),number(q,'limit',50,1,200))})
                    if action=='audit': return self.send(200,{'data':admin.audit_rows()})
                if method=='POST':
                    if action=='merchants': return self.send(201,admin.create_merchant(self.body()))
                    if action=='keys': return self.send(201,admin.issue(self.body()))
                    if action=='keys/revoke': return self.send(200,admin.revoke(self.body()))
                    if action=='webhooks': return self.send(200,admin.configure_webhook(self.body()))
                    if action=='backup':
                        if self.body()!={}: raise Problem(422,'invalid_fields')
                        return self.send(201,admin.backup())
                raise Problem(404,'not_found')
            pub=re.fullmatch(r'/api/v3/public/([A-Za-z0-9_-]{43})',path)
            if method=='GET' and pub: return self.send(200,gateway.public(pub[1]))
            key=self.headers.get('X-Lunna-Key','')
            if path=='/api/v3/orders':
                if method=='POST':
                    merchant=gateway.authorize(key,'orders:write'); order,created=gateway.create(merchant,self.body());return self.send(201 if created else 200,order)
                if method=='GET':
                    merchant=gateway.authorize(key,'orders:read');return self.send(200,{'data':gateway.orders(merchant,number(q,'limit',50,1,200),number(q,'offset',0,0,100000))})
            if method=='GET' and path=='/api/v3/events':
                merchant=gateway.authorize(key,'events:read');return self.send(200,{'data':gateway.events(merchant,number(q,'after',0,0,2**63-1),number(q,'limit',50,1,200))})
            m=re.fullmatch(r'/api/v3/orders/([a-f0-9]{32})(?:/(simulate|cancel))?',path)
            if m:
                oid,action=m.groups()
                if method=='GET' and not action: return self.send(200,gateway.get(gateway.authorize(key,'orders:read'),oid))
                if method=='POST' and action:
                    merchant=gateway.authorize(key,'sandbox:simulate' if action=='simulate' else 'orders:write')
                    if self.body()!={}: raise Problem(422,'invalid_fields')
                    return self.send(200,gateway.change(merchant,oid,action))
            raise Problem(404,'not_found')
        def dispatch(self,method):
            try: self.route(method)
            except Problem as e: self.send(e.status,{'error':e.code})
            except Exception: self.send(500,{'error':'internal'})
        def do_GET(self): self.dispatch('GET')
        def do_POST(self): self.dispatch('POST')
    return ThreadingHTTPServer(('127.0.0.1',port),Handler)

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--db',default=str(ROOT/'data'/'sandbox.sqlite3'))
    sub=p.add_subparsers(dest='cmd',required=True)
    s=sub.add_parser('serve');s.add_argument('--port',type=int,default=8766)
    m=sub.add_parser('merchant');m.add_argument('name')
    k=sub.add_parser('key');k.add_argument('name');k.add_argument('--scopes',required=True)
    sub.add_parser('revoke')
    sub.add_parser('admin-key',help='Create or rotate the local sandbox admin key')
    a=p.parse_args()
    if a.cmd=='serve' and not 1024<=a.port<=65535: p.error('port must be 1024..65535')
    # Restrict storage to a new local sandbox database; never open a legacy DB.
    db=Path(a.db).resolve()
    if not db.name.startswith('sandbox') or db.suffix!='.sqlite3': p.error('database must be named sandbox*.sqlite3')
    try:
        g=Gateway(db)
        if a.cmd=='merchant': print('Sandbox signing secret (keep private):',g.create_merchant(a.name))
        elif a.cmd=='key': print('Sandbox key (keep private):',g.issue_key(a.name,a.scopes.split(',')))
        elif a.cmd=='revoke': print('Revoked:',g.revoke_key(getpass.getpass('Sandbox key: ')))
        elif a.cmd=='admin-key': print('Local sandbox admin key (keep private):',Admin(g).rotate())
        else:
            delivery=LocalDelivery(Admin(g))
            with make_server(g,a.port) as http:
                delivery.start()
                print(f'Lunna V3 SANDBOX http://127.0.0.1:{a.port}',flush=True)
                try: http.serve_forever()
                except KeyboardInterrupt: pass
                finally: delivery.close()
    except Problem as e: p.exit(1,e.code+'\n')
if __name__=='__main__': main()
