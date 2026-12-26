# Lightweight requests-compatible client using Python standard library.
import urllib.request as u,urllib.parse as p,urllib.error as e,http.cookiejar as cj,json as js
class Response:
 def __init__(self,r):
  self.status_code=r.code;self.headers=r.headers;self.content=r.read();self.text=self.content.decode('utf-8','replace')
 def json(self):return js.loads(self.text)
class NoRedirect(u.HTTPRedirectHandler):
 def redirect_request(self,*args,**kwargs):return None
class Session:
 def __init__(self):self.jar=cj.CookieJar()
 def request(self,method,url,data=None,json=None,headers=None,allow_redirects=True,timeout=10):
  heads=dict(headers or {})
  if json is not None: data=js.dumps(json).encode();heads['Content-Type']='application/json'
  elif data is not None:data=p.urlencode(data,doseq=True).encode();heads['Content-Type']='application/x-www-form-urlencoded'
  handlers=[u.ProxyHandler({}),u.HTTPCookieProcessor(self.jar)]
  if not allow_redirects:handlers.append(NoRedirect())
  op=u.build_opener(*handlers);req=u.Request(url,data=data,method=method,headers=heads)
  try:return Response(op.open(req,timeout=timeout))
  except e.HTTPError as err:return Response(err)
 def get(self,url,**kwargs):return self.request('GET',url,**kwargs)
 def post(self,url,**kwargs):return self.request('POST',url,**kwargs)
def get(url,**k):return Session().get(url,**k)
