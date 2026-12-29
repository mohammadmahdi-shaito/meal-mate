import local_http as requests,time,sys,re,json,datetime
from html.parser import HTMLParser
# This suite modifies and locks demo users, adds recipes, changes sample prices,
# and consumes/discards demo stock. Run only against a disposable freshly seeded DB.
if len(sys.argv)!=2 or sys.argv[1]!='--disposable-demo':
 print('Run only against a fresh disposable demo database: python scripts/smoke_test.py --disposable-demo')
 sys.exit(2)
base='http://127.0.0.1:18080'
class Parse(HTMLParser):
 def __init__(self,html):super().__init__();self.token=None;self.feed(html)
 def handle_starttag(self,tag,attrs):
  a=dict(attrs)
  if tag=='input' and a.get('name')=='_csrf':self.token=a.get('value')
def check(test,condition,detail=''):
 print(('PASS ' if condition else 'FAIL ')+test+' '+str(detail)[:400],flush=True)
 if not condition: errors.append(test)
errors=[]
def token(s,path='/pantry'):
 r=s.get(base+path);return Parse(r.text).token
def login(email,passw):
 s=requests.Session();r=s.get(base+'/login');t=Parse(r.text).token;check('login page renders',r.status_code==200 and t,r.status_code);r=s.post(base+'/login',data={'email':email,'password':passw,'_csrf':t},allow_redirects=False);check('sign in '+email,r.status_code==302 and '/pantry' in r.headers.get('Location',''),(r.status_code,r.headers.get('Location')));return s
def page(s,path):
 r=s.get(base+path);check('page '+path,r.status_code==200 and 'shell' in r.text,(r.status_code,len(r.content)));return r
def api(s,path,method='GET',payload=None,expect=200):
 headers={}
 if method!='GET':
  c=s.get(base+'/api/csrf');headers[c.json()['data']['headerName']]=c.json()['data']['token']
 r=s.request(method,base+'/api'+path,json=payload,headers=headers)
 check(method+' /api'+path,r.status_code==expect,(r.status_code,r.text[:180]));return r
def form(s,path,fields,expect=302):
 fields=dict(fields);fields['_csrf']=token(s,path.split('?')[0] if path!='/recipe' else '/recipe?id='+str(fields.get('recipe_id',1)))
 r=s.post(base+path,data=fields,allow_redirects=False);check('form '+path+' '+str(fields.get('action','')),r.status_code==expect,(r.status_code,r.headers.get('Location')));return r
for i in range(45):
 try:
  if requests.get(base+'/login',timeout=2).status_code==200:break
 except:pass
 time.sleep(1)
else:print('Server not ready');sys.exit(2)
anon=requests.get(base+'/api/pantry',allow_redirects=False);check('anonymous API denied',anon.status_code==401,anon.status_code)
s=login('demo.1@mealmate.test','Pantry#2026')
a=login('demo.admin@mealmate.test','Pantry#2026')
u2=login('demo.2@mealmate.test','Pantry#2026')
for path in ['/pantry','/recipes','/recipe?id=1','/recipe-new','/ingredients','/use-first','/week','/week?view=day','/lists','/stores','/waste']:
 page(s,path)
check('former demo removed',s.get(base+'/security-demo').status_code==404)
check('branding', 'Meal Mate' in s.get(base+'/pantry').text and 'security-demo' not in s.get(base+'/pantry').text)
page(a,'/admin');page(a,'/stores')
r=s.get(base+'/admin');check('admin page denied to user',r.status_code==403,r.status_code)
r=s.post(base+'/pantry',data={'action':'discard_expired'},allow_redirects=False);check('missing CSRF denied',r.status_code==403,r.status_code)
allp=api(s,'/pantry').json()['data'];check('pantry scoped',all(x['user_id']==1 for x in allp))
api(s,'/pantry/expiring?days=5');api(s,'/recipes');api(s,'/recipes/1');api(s,'/recipes/1/feasibility');api(s,'/recipes/1/missing');api(s,'/recipes/1/substitutes');api(s,'/use-first');api(s,'/waste')
today=datetime.date.today();start=today-datetime.timedelta(days=today.weekday());end=start+datetime.timedelta(days=6)
api(s,f'/meal-plans?from={start}&to={end}')
api(s,'/grocery-lists');api(s,'/grocery-lists/2/prices')
api(u2,'/grocery-lists/2',expect=404);api(u2,'/grocery-lists/2/prices',expect=404)
b=api(s,'/pantry','POST',{'ingredientId':1,'quantity':15},201)
if b.status_code==201:
 bid=b.json()['data']['pantryItemId'];form(u2,'/pantry',{'action':'use','pantry_item_id':bid,'quantity':2});check('cross-user pantry write rejected',any(x['pantry_item_id']==bid and float(x['quantity'])==15 for x in api(s,'/pantry').json()['data']))
 form(s,'/pantry',{'action':'use','pantry_item_id':bid,'quantity':3});check('pantry quantity changed',any(x['pantry_item_id']==bid and float(x['quantity'])==12 for x in api(s,'/pantry').json()['data']))
l=api(s,'/grocery-lists','POST',expect=201)
if l.status_code==201:
 lid=l.json()['data']['listId'];api(s,f'/grocery-lists/{lid}/items','POST',{'ingredientId':2,'quantity':50});before=len(api(s,'/pantry').json()['data'])
 api(s,f'/grocery-lists/{lid}/purchase','POST',{'ingredientId':2,'expiryDate':None});check('purchase trigger added pantry batch',len(api(s,'/pantry').json()['data'])==before+1)
 api(u2,f'/grocery-lists/{lid}/items','POST',{'ingredientId':3,'quantity':1},404)
r=api(s,'/meal-plans','POST',{'date':str(today+datetime.timedelta(days=21)),'mealType':'lunch','recipeId':1,'servings':1},201)
if r.status_code==201:
 pid=r.json()['data']['planId'];api(u2,f'/meal-plans/{pid}','DELETE',expect=404);api(s,f'/meal-plans/{pid}','DELETE')
api(s,'/grocery-lists/from-recipe','POST',{'recipeId':5,'servings':2})
api(s,'/grocery-lists/from-plan','POST',{'from':str(start),'to':str(end)})
# new recipe form and safe admin-only catalog operation
r=s.post(base+'/recipe-new',data=[('_csrf',token(s,'/recipe-new')),('title','Migration Smoke Recipe'),('instructions','Mix the ingredients.'),('servings','2'),('calories','120'),('ing[]','1'),('qty[]','2')],allow_redirects=False)
check('create recipe form',r.status_code==302 and '/recipe?id=' in r.headers.get('Location',''),(r.status_code,r.headers.get('Location')))
if '/recipe?id=' in r.headers.get('Location',''):
 rid=int(r.headers['Location'].split('=')[-1]);r2=s.post(base+'/recipes',data={'recipe_id':rid,'_csrf':token(s,'/recipes'),'action':'deactivate'},allow_redirects=False);check('user cannot deactivate shared recipe',r2.status_code==403,r2.status_code)
 r3=a.post(base+'/recipes',data={'recipe_id':rid,'_csrf':token(a,'/recipes'),'action':'deactivate'},allow_redirects=False);check('admin can deactivate',r3.status_code==302,r3.status_code)
# safe actual cooking and triggered waste
before=api(s,'/waste').json()['data']['cooked']
r=s.post(base+'/recipe',data={'recipe_id':'1','servings':'1','do':'cook','_csrf':token(s,'/recipe?id=1')},allow_redirects=False)
check('recipe cooking redirects',r.status_code==302 and '/pantry' in r.headers.get('Location',''),r.status_code)
check('cook procedure wrote cook history',api(s,'/waste').json()['data']['cooked']==before+1)
before=api(s,'/waste').json()['data']['totals']['n'];form(s,'/pantry',{'action':'discard_expired'})
check('discard trigger records waste',api(s,'/waste').json()['data']['totals']['n']>before)
r=s.post(base+'/stores',data={'store_id':1,'ingredient_id':1,'pack_size':'500','price':'1.79','in_stock':'1','_csrf':token(s,'/stores')},allow_redirects=False);check('regular user price write denied',r.status_code==403,r.status_code)
r=a.post(base+'/stores',data={'store_id':1,'ingredient_id':1,'pack_size':'500','price':'1.79','in_stock':'1','_csrf':token(a,'/stores')},allow_redirects=False);check('admin price write',r.status_code==302,r.status_code)
check('price procedure persisted',any(x['ingredient_id']==1 and float(x['price'])==1.79 for x in api(a,'/stores/1/prices').json()['data']))
reg=requests.Session();r=reg.post(base+'/register',data={'name':'Smoke Tester','email':'smoke.new@mealmate.test','password':'LocalSmokePass42','goal':'2000','_csrf':token(reg,'/login')},allow_redirects=False)
check('register session auto-login',r.status_code==302 and '/pantry' in r.headers.get('Location',''),r.headers.get('Location'))
check('new user has empty pantry',api(reg,'/pantry').json()['data']==[])
r=reg.post(base+'/logout',data={'_csrf':token(reg,'/pantry')},allow_redirects=False);check('logout',r.status_code==302 and 'logout' in r.headers.get('Location',''),r.headers.get('Location'))
check('logged-out API denied',reg.get(base+'/api/pantry',allow_redirects=False).status_code==401)
# login failure lockout
for k in range(5):
 ss=requests.Session();t=token(ss,'/login');ss.post(base+'/login',data={'email':'demo.2@mealmate.test','password':'wrong','_csrf':t},allow_redirects=False)
ss=requests.Session();r=ss.post(base+'/login',data={'email':'demo.2@mealmate.test','password':'Pantry#2026','_csrf':token(ss,'/login')},allow_redirects=False);check('5 failures lock account','error' in r.headers.get('Location',''),r.headers.get('Location'))
print('FAILURES',errors,flush=True)
sys.exit(bool(errors))
