import tempfile,threading,unittest,sqlite3
from pathlib import Path
from contextlib import closing
from unittest.mock import patch
from gateway import Gateway, Problem
from webhook import Dispatcher
from examples.webhook_receiver import make_receiver

class WebhookTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.path=Path(self.tmp.name)
        self.g=Gateway(self.path/'sandbox.sqlite3');self.secret=self.g.create_merchant('shop');self.g.create_merchant('other')
        self.receiver_db=self.path/'sandbox-receiver.sqlite3'
        self.s=make_receiver(self.secret,self.receiver_db,0);self.port=self.s.server_address[1]
        self.t=threading.Thread(target=self.s.serve_forever,daemon=True);self.t.start()
        self.d=Dispatcher(self.g,'shop',self.port)
    def tearDown(self):
        self.s.shutdown();self.s.server_close();self.t.join();self.tmp.cleanup()
    def create(self,merchant='shop'):
        return self.g.create(merchant,{'orderId':'ONE','amount':50000})[0]
    def count(self):
        with closing(sqlite3.connect(self.receiver_db)) as c:return c.execute('SELECT COUNT(*) FROM received').fetchone()[0]
    def test_receiver_closes_connections(self):
        # Keep references deliberately: GC must not be responsible for closing SQLite.
        db=self.path/'sandbox-close-check.sqlite3'
        connections=[]
        original_connect=sqlite3.connect
        def tracked_connect(path,*args,**kwargs):
            connection=original_connect(path,*args,**kwargs)
            if Path(path)==db: connections.append(connection)
            return connection
        with patch('examples.webhook_receiver.sqlite3.connect',side_effect=tracked_connect):
            s=make_receiver(self.secret,db,0)
            t=threading.Thread(target=s.serve_forever,daemon=True);t.start()
            try:
                self.create()
                self.assertEqual(Dispatcher(self.g,'shop',s.server_address[1]).step(),(1,True))
            finally:
                s.shutdown();s.server_close();t.join()
        self.assertEqual(len(connections),2)
        for connection in connections:
            with self.assertRaises(sqlite3.ProgrammingError):
                connection.execute('SELECT 1')
        # On Windows, open handles prevent unlink even when no transaction is active.
        db.unlink()
        self.assertFalse(db.exists())
    def test_deliver_and_restart(self):
        o=self.create();self.g.change('shop',o['id'],'simulate')
        self.assertEqual(self.d.step(),(2,True));self.assertEqual(self.count(),2)
        self.assertEqual(Dispatcher(self.g,'shop',self.port).step(),(0,True))
    def test_retry_after_failed_delivery(self):
        self.create();original=self.d.send;self.d.send=lambda _:False
        self.assertEqual(self.d.step(),(0,False));self.assertEqual(self.d.cursor(),0)
        self.d.send=original;self.assertEqual(self.d.step(),(1,True));self.assertEqual(self.count(),1)
    def test_replay_and_tampering(self):
        self.create();e=self.g.events('shop')[0];self.assertTrue(self.d.send(e));self.assertTrue(self.d.send(e));self.assertEqual(self.count(),1)
        e['payload']['order']['amount']=1000;self.assertFalse(self.d.send(e));self.assertEqual(self.count(),1)
    def test_isolation(self):
        self.create('other');self.create();self.assertEqual(self.d.step(),(1,True));self.assertEqual(self.count(),1)
        other=Dispatcher(self.g,'other',self.port);self.assertEqual(other.step(),(0,False));self.assertEqual(other.cursor(),0)
    def test_invalid_destination(self):
        for port in [80,'https://example.test',True,65536]:
            with self.assertRaises(ValueError):Dispatcher(self.g,'shop',port)
        with self.assertRaises(Problem):Dispatcher(self.g,'unknown',self.port)
    def test_no_redirect(self):
        from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
        class Redirect(BaseHTTPRequestHandler):
            def log_message(self,*args):pass
            def do_POST(self):
                self.send_response(302);self.send_header('Location',f'http://127.0.0.1:{target}/webhook/sandbox');self.end_headers()
        target=self.port;s=ThreadingHTTPServer(('127.0.0.1',0),Redirect);t=threading.Thread(target=s.serve_forever,daemon=True);t.start()
        try:
            self.create();d=Dispatcher(self.g,'shop',s.server_address[1]);self.assertEqual(d.step(),(0,False));self.assertEqual(d.cursor(),0);self.assertEqual(self.count(),0)
        finally:s.shutdown();s.server_close();t.join()
