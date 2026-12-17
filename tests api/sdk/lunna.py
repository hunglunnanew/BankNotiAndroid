"""Server-side sandbox client; deliberately restrict to loopback."""
import json, urllib.request, urllib.parse
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs): return None

class Client:
    def __init__(self,key,base='http://127.0.0.1:8766'):
        u=urllib.parse.urlsplit(base)
        if u.scheme!='http' or u.hostname not in ('127.0.0.1','localhost') or u.username or u.password or u.path not in ('','/') or u.query or u.fragment: raise ValueError('Sandbox loopback only')
        self.base=base.rstrip('/');self.key=key;self.opener=urllib.request.build_opener(urllib.request.ProxyHandler({}),NoRedirect())
    def request(self,path,body=None):
        if not path.startswith('/api/v3/'): raise ValueError('Invalid path')
        data=None if body is None else json.dumps(body).encode(); req=urllib.request.Request(self.base+path,data=data,headers={'X-Lunna-Key':self.key,'Content-Type':'application/json'})
        with self.opener.open(req,timeout=10) as response: return json.load(response)
    def create(self,order_id,amount): return self.request('/api/v3/orders',{'orderId':order_id,'amount':amount,'mode':'sandbox'})
    def get(self,oid): return self.request('/api/v3/orders/'+urllib.parse.quote(oid,safe=''))
    def events(self,after=0): return self.request('/api/v3/events?after='+str(int(after)))
