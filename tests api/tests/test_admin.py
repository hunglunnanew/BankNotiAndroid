import json, tempfile, threading, unittest, urllib.request, urllib.error, sqlite3, time
from pathlib import Path
from contextlib import closing
from gateway import Gateway, Problem, SCOPES
from gateway_server import make_server
from admin import Admin, LocalDelivery
from examples.webhook_receiver import make_receiver

class AdminTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.root=Path(self.tmp.name);self.g=Gateway(self.root/'sandbox.sqlite3');self.secret=self.g.create_merchant('old-shop');self.key=self.g.issue_key('old-shop',SCOPES);self.old=self.g.create('old-shop',{'orderId':'OLD','amount':50000})[0];self.a=Admin(self.g);self.admin=self.a.rotate()
    def tearDown(self):self.tmp.cleanup()
    def test_existing_db_preserved_and_rotation(self):
        self.assertEqual(self.g.get('old-shop',self.old['id']),self.old);self.assertEqual(self.g.authorize(self.key,'orders:read'),'old-shop');self.a.authorize(self.admin)
        new=Admin(Gateway(self.g.path)).rotate();self.a.authorize(new)
        with self.assertRaises(Problem):self.a.authorize(self.admin)
        with self.assertRaises(Problem):self.a.authorize(self.key)
        with self.g.db() as c:self.assertNotEqual(c.execute('SELECT hash FROM sandbox_admin').fetchone()[0],new)
    def test_merchants_keys_and_revoke(self):
        result=self.a.create_merchant({'name':'second'});self.assertIn('signingSecret',result)
        self.assertNotIn('signingSecret',json.dumps(self.a.merchants()));issued=self.a.issue({'merchant':'second','scopes':['orders:read']});key=issued['key'];self.assertEqual(self.g.authorize(key,'orders:read'),'second')
        rows=self.a.keys();self.assertNotIn(key,json.dumps(rows));kid=next(r['id'] for r in rows if r['merchant']=='second');self.assertTrue(self.a.revoke({'id':kid})['changed']);self.assertFalse(self.a.revoke({'id':kid})['changed'])
        with self.assertRaises(Problem):self.g.authorize(key,'orders:read')
        self.assertEqual(self.g.authorize(self.key,'orders:read'),'old-shop')
        for bad in ({'merchant':'second','scopes':['admin']},{'merchant':'second','scopes':[{}]},{'merchant':42,'scopes':['orders:read']}):
            with self.assertRaises(Problem):self.a.issue(bad)
    def test_order_filters_stats_and_pagination(self):
        self.a.create_merchant({'name':'second'});o=self.g.create('second',{'orderId':'NEW','amount':10000})[0];self.g.change('second',o['id'],'simulate');stats=self.a.stats();self.assertEqual(stats['merchants'],2);self.assertFalse(stats['verified']);self.assertEqual(sum(x['count'] for x in stats['orders']),2)
        self.assertEqual(self.a.orders(merchant='old-shop')['total'],1);self.assertEqual(self.a.orders(state='SIMULATED_SUCCESS')['data'][0]['external_id'],'NEW');self.assertEqual(self.a.orders(search='ol')['data'][0]['external_id'],'OLD');self.assertEqual(self.a.orders(search="' OR 1=1 --")['total'],0)
        self.assertNotEqual(self.a.orders(limit=1)['data'],self.a.orders(limit=1,offset=1)['data'])
    def test_backup_and_audit(self):
        name=self.a.backup()['file'];p=self.root/name;self.assertTrue(p.is_file());self.assertTrue(name.startswith('sandbox-backup-'))
        with closing(sqlite3.connect(p)) as c:self.assertEqual(c.execute('PRAGMA integrity_check').fetchone()[0],'ok');self.assertEqual(c.execute('SELECT count(*) FROM orders').fetchone()[0],1)
        audit=json.dumps(self.a.audit_rows());self.assertIn('backup.create',audit);self.assertNotIn(self.admin,audit);self.assertNotIn(self.secret,audit)
    def test_webhook_rejects_remote(self):
        for x in [True,80,65536,'https://example.test']:
            with self.assertRaises(Problem):self.a.configure_webhook({'merchant':'old-shop','port':x,'enabled':True})
        with self.assertRaises(Problem):self.a.configure_webhook({'merchant':'old-shop','port':8768,'enabled':True,'url':'https://example.test'})
        self.assertEqual(self.a.webhooks(),[])
    def test_webhook_background_delivery_and_restart(self):
        receiver=make_receiver(self.secret,self.root/'sandbox-receiver.sqlite3',0);thread=threading.Thread(target=receiver.serve_forever);thread.start();worker=LocalDelivery(self.a)
        try:
            self.a.configure_webhook({'merchant':'old-shop','port':receiver.server_address[1],'enabled':True});self.assertEqual(self.a.webhooks()[0]['pending'],1);worker.start();deadline=time.monotonic()+7
            while self.a.webhooks()[0]['pending'] and time.monotonic()<deadline:time.sleep(.05)
            self.assertEqual(self.a.webhooks()[0]['pending'],0);worker.close();new=LocalDelivery(Admin(Gateway(self.g.path)));new.cycle();self.assertEqual(self.a.webhooks()[0]['pending'],0)
            self.a.configure_webhook({'merchant':'old-shop','port':receiver.server_address[1],'enabled':False});self.g.change('old-shop',self.old['id'],'simulate');new.cycle();self.assertEqual(self.a.webhooks()[0]['pending'],1)
        finally:worker.close();receiver.shutdown();receiver.server_close();thread.join()
        with closing(sqlite3.connect(self.root/'sandbox-receiver.sqlite3')) as c:self.assertEqual(c.execute('SELECT count(*) FROM received').fetchone()[0],1)
    def test_events_exclude_secrets(self):
        result=self.a.events('old-shop');self.assertEqual(result[0]['event'],'sandbox.order.created');self.assertNotIn('signature',result[0]);self.assertNotIn(self.secret,json.dumps(result))

class AdminHTTPTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.g=Gateway(Path(self.tmp.name)/'sandbox.sqlite3');self.a=Admin(self.g);self.key=self.a.rotate();self.g.create_merchant('shop');self.merchant=self.g.issue_key('shop',SCOPES);self.s=make_server(self.g,0);self.t=threading.Thread(target=self.s.serve_forever);self.t.start();self.url='http://127.0.0.1:'+str(self.s.server_address[1])
    def tearDown(self):self.s.shutdown();self.s.server_close();self.t.join();self.tmp.cleanup()
    def request(self,path,body=None,key=None,headers=None):
        h={'Content-Type':'application/json'};h.update(headers or {})
        if key:h['X-Lunna-Admin']=key
        req=urllib.request.Request(self.url+path,data=None if body is None else json.dumps(body).encode(),headers=h)
        try:
            with urllib.request.urlopen(req,timeout=4) as r:return r.status,json.load(r)
        except urllib.error.HTTPError as e:
            with e:return e.code,json.load(e)
    def test_admin_auth_origin_and_scope(self):
        p='/api/v3/admin/stats';self.assertEqual(self.request(p)[0],401);self.assertEqual(self.request(p,key=self.merchant)[0],401);self.assertEqual(self.request(p,key=self.key,headers={'Origin':'https://example.test'})[0],403);self.assertEqual(self.request(p,key=self.key,headers={'Host':'example.test'})[0],403);self.assertEqual(self.request(p+'?key='+self.key)[0],401);self.assertEqual(self.request(p,key=self.key)[0],200)
        self.assertEqual(self.request('/api/v3/orders',headers={'X-Lunna-Key':self.key})[0],401)
    def test_admin_http_flow(self):
        p='/api/v3/admin/';self.assertEqual(self.request(p+'merchants',{'name':'second'},self.key)[0],201);s,k=self.request(p+'keys',{'merchant':'second','scopes':['orders:read','orders:write']},self.key);self.assertEqual(s,201);self.assertEqual(self.request('/api/v3/orders',{'orderId':'NEW','amount':50000,'mode':'sandbox'},headers={'X-Lunna-Key':k['key']})[0],201)
        self.assertEqual(self.request(p+'orders?merchant=second',key=self.key)[1]['total'],1);self.assertEqual(self.request(p+'orders?limit=999',key=self.key)[0],422);self.assertEqual(self.request(p+'backup',{},self.key)[0],201);self.assertEqual(self.request(p+'audit',key=self.key)[0],200);self.assertEqual(self.request('/api/v3/health')[1]['liveEnabled'],False)
    def test_static_and_private_files(self):
        for p,needle in [('/admin',b'LUNNA'),('/admin.js',b'X-Lunna-Admin'),('/admin.css',b'--surface')]:
            with urllib.request.urlopen(self.url+p,timeout=3) as r:self.assertIn(needle,r.read());self.assertEqual(r.headers['Cache-Control'],'no-store')
        self.assertEqual(self.request('/data/sandbox.sqlite3')[0],404);self.assertEqual(self.request('/key.txt')[0],404);self.assertEqual(self.request('/admin.py')[0],404)
