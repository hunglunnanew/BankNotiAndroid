import concurrent.futures, json, tempfile, threading, unittest, urllib.request, urllib.error
from pathlib import Path
from gateway import Gateway, Problem, verify_event, SCOPES
from gateway_server import make_server

class GatewayTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.path=Path(self.tmp.name)/'sandbox.sqlite3';self.t=1000
        self.g=Gateway(self.path,lambda:self.t);self.secret=self.g.create_merchant('shop-a');self.g.create_merchant('shop-b')
        self.key=self.g.issue_key('shop-a',SCOPES)
    def tearDown(self): self.tmp.cleanup()
    def create(self,**kw): return self.g.create('shop-a',dict(orderId='A',amount=50000,**kw))[0]
    def test_persistence(self):
        o=self.create();self.assertEqual(Gateway(self.path,lambda:self.t).get('shop-a',o['id']),o)
    def test_duplicate(self):
        a=self.create();b,created=self.g.create('shop-a',{'orderId':'A','amount':50000});self.assertFalse(created);self.assertEqual(a,b);self.assertEqual(len(self.g.events('shop-a')),1)
        with self.assertRaises(Problem): self.g.create('shop-a',{'orderId':'A','amount':60000})
    def test_concurrent_create(self):
        with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool: rows=list(pool.map(lambda _: self.create(),range(24)))
        self.assertEqual(len({r['id'] for r in rows}),1);self.assertEqual(len(self.g.events('shop-a')),1)
    def test_scopes_revocation(self):
        key=self.g.issue_key('shop-a',['orders:read']);self.assertEqual(self.g.authorize(key,'orders:read'),'shop-a')
        with self.assertRaises(Problem) as cm: self.g.authorize(key,'orders:write')
        self.assertEqual(cm.exception.status,403);self.assertTrue(self.g.revoke_key(key))
        with self.assertRaises(Problem): self.g.authorize(key,'orders:read')
    def test_isolation(self):
        o=self.create();self.assertEqual(self.g.orders('shop-b'),[]);self.assertEqual(self.g.events('shop-b'),[])
        with self.assertRaises(Problem): self.g.get('shop-b',o['id'])
        with self.assertRaises(Problem): self.g.change('shop-b',o['id'],'simulate')
    def test_no_live(self):
        with self.assertRaises(Problem): self.create(mode='live')
        for data in ({'orderId':'X','amount':True},{'orderId':'X','amount':0},{'orderId':'X','amount':1.5},{'orderId':'X','amount':5000,'status':'PAID'},{'orderId':'X','amount':5000,'callbackUrl':'http://example.test'}):
            with self.assertRaises(Problem): self.g.create('shop-a',data)
    def test_simulate_terminal(self):
        o=self.create();a=self.g.change('shop-a',o['id'],'simulate');b=self.g.change('shop-a',o['id'],'simulate');self.assertEqual(a,b);self.assertEqual(a['status'],'SIMULATED_SUCCESS');self.assertFalse(a['verified']);self.assertEqual(len(self.g.events('shop-a')),2)
        with self.assertRaises(Problem): self.g.change('shop-a',o['id'],'cancel')
    def test_cancel(self):
        o=self.create();self.assertEqual(self.g.change('shop-a',o['id'],'cancel')['status'],'CANCELLED')
        with self.assertRaises(Problem): self.g.change('shop-a',o['id'],'simulate')
    def test_expiry(self):
        o=self.create(expiresIn=60);self.t=1060
        with self.assertRaises(Problem): self.g.change('shop-a',o['id'],'simulate')
        self.assertEqual(self.g.get('shop-a',o['id'])['status'],'EXPIRED');self.assertEqual(len(self.g.events('shop-a')),2)
    def test_signatures(self):
        self.create();e=self.g.events('shop-a')[0];self.assertTrue(verify_event(self.secret,e['payload'],e['signature']));e['payload']['order']['amount']=1;self.assertFalse(verify_event(self.secret,e['payload'],e['signature']))
    def test_public(self):
        o=self.create();p=self.g.public(o['checkoutPath'].split('/')[-1]);self.assertNotIn('checkoutPath',p);self.assertNotIn('merchant',p);self.assertFalse(p['verified'])
    def test_pagination(self):
        self.create();self.g.create('shop-a',{'orderId':'B','amount':1000});self.assertNotEqual(self.g.orders('shop-a',1,0),self.g.orders('shop-a',1,1));events=self.g.events('shop-a',limit=1);self.assertEqual(len(self.g.events('shop-a',after=events[0]['sequence'])),1)

class HTTPTest(GatewayTest):
    # Run HTTP tests only, inherit fixture methods but not core tests via loader below.
    def setUp(self):
        super().setUp();self.server=make_server(self.g,0);self.thread=threading.Thread(target=self.server.serve_forever,daemon=True);self.thread.start();self.url='http://127.0.0.1:'+str(self.server.server_address[1])
    def tearDown(self): self.server.shutdown();self.server.server_close();self.thread.join();super().tearDown()
    def req(self,path,data=None,key=None,extra=None):
        headers={'Content-Type':'application/json'};headers.update(extra or {})
        if key: headers['X-Lunna-Key']=key
        req=urllib.request.Request(self.url+path,data=None if data is None else json.dumps(data).encode(),headers=headers)
        try:
            with urllib.request.urlopen(req,timeout=3) as r:return r.status,json.load(r)
        except urllib.error.HTTPError as e:
            with e: return e.code,json.load(e)
    def test_http_flow(self):
        self.assertEqual(self.req('/api/v3/health')[1]['liveEnabled'],False)
        data={'orderId':'HTTP','amount':50000};s,o=self.req('/api/v3/orders',data,self.key);self.assertEqual(s,201)
        self.assertEqual(self.req('/api/v3/orders',data,self.key)[0],200)
        self.assertEqual(self.req('/api/v3/public/'+o['checkoutPath'].split('/')[-1])[0],200)
        self.assertEqual(self.req('/api/v3/orders/'+o['id']+'/simulate',{},self.key)[1]['status'],'SIMULATED_SUCCESS')
        self.assertEqual(self.req('/api/v3/events',key=self.key)[0],200)
    def test_http_security(self):
        self.assertEqual(self.req('/api/v3/orders')[0],401);self.assertEqual(self.req('/api/v3/orders?key='+self.key)[0],401)
        self.assertEqual(self.req('/api/v3/health',extra={'Origin':'https://example.test'})[0],403)
        self.assertEqual(self.req('/api/v3/health',extra={'Host':'example.test'})[0],403)
        self.assertEqual(self.req('/api/v3/orders',{'orderId':'X','amount':1000,'mode':'live'},self.key)[0],422)
        self.assertEqual(self.req('/api/transactions',{},self.key)[0],404)
        self.assertEqual(self.req('/key.txt')[0],404)
        self.assertEqual(self.req('/api/v3/orders?limit=201',key=self.key)[0],422)
    def test_http_static(self):
        with urllib.request.urlopen(self.url+'/',timeout=3) as r:
            self.assertIn(b'Checkout Sandbox',r.read());self.assertEqual(r.headers['Cache-Control'],'no-store');self.assertIn("script-src 'self'",r.headers['Content-Security-Policy'])

def load_tests(loader,tests,pattern):
    suite=loader.loadTestsFromTestCase(GatewayTest)
    suite.addTests(HTTPTest(n) for n in ('test_http_flow','test_http_security','test_http_static'))
    return suite
