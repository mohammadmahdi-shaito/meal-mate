"""Integration against a fresh, disposable dev fixture with mock_ai.py."""
from concurrent.futures import ThreadPoolExecutor
import datetime as dt
import json
import sys
import time
import local_http

if sys.argv[1:] != ["--disposable-demo"]:
    raise SystemExit("Requires --disposable-demo")
base = "http://127.0.0.1:18080"
for _ in range(50):
    try:
        if local_http.get(base + "/login").status_code == 200:
            break
    except OSError:
        pass
    time.sleep(1)


def account(email):
    import re
    s = local_http.Session()
    csrf = re.search(r'name="_csrf" value="([^"]+)"', s.get(base + "/login").text)[1]
    s.post(base + "/login", data={"email": email, "password": "Pantry#2026", "_csrf": csrf})
    s.headers = {"X-CSRF-TOKEN": s.get(base + "/api/csrf").json()["data"]["token"]}
    return s


def post(s, path, data=None):
    return s.post(base + "/api/assistant" + path, json=data, headers=s.headers, timeout=45)


def tool(name, **args):
    r = post(owner, "", {"message": json.dumps({"name": name, "args": args})})
    assert r.status_code == 200, (r.status_code, r.text)
    return r.json()


def decide(data, decision="confirm", s=None):
    return post(s or owner, "/proposals/" + data["proposalId"] + "/" + decision).status_code


def pantry():
    return owner.get(base + "/api/pantry").json()["data"]


owner = account("demo.1@mealmate.test")
other = account("demo.admin@mealmate.test")
assert owner.post(base + "/api/assistant", json={"message":"hello"}).status_code == 403
assert local_http.Session().post(base + "/internal/ai/tools", json={"name":"get_pantry","args":{}}).status_code == 403
assert post(owner, "", {"message":"offline"}).status_code == 503
start = dt.date.today() + dt.timedelta(days=42)
end = start + dt.timedelta(days=6)
url = base + f"/api/meal-plans?from={start}&to={end}"
assert not owner.get(url).json()["data"]["meals"]
plan = tool("plan",start=str(start),end=str(end),slots=["dinner"],servings=1,
            requested=[1,5,6],filters={},createList=True)
assert len(plan["plan"]["meals"]) == 7 and {1,5,6} <= {m["recipeId"] for m in plan["plan"]["meals"]}
assert not owner.get(url).json()["data"]["meals"]
assert other.get(base+"/api/assistant/history").json()==[]
assert post(owner,"",{"message":"context"}).json()["answer"]=="Context retained"
assert decide(plan, s=other) == 409
revision = post(owner,"",{"message":"Keep the first three meals and change the rest"}).json()
assert revision["plan"]["meals"][:3] == plan["plan"]["meals"][:3]
assert revision["plan"]["meals"][3:] != plan["plan"]["meals"][3:]
assert decide(plan) == 409
plan = revision
with ThreadPoolExecutor(2) as pool:
    assert sorted(pool.map(decide,[plan,plan])) == [200,409]
meals = owner.get(url).json()["data"]["meals"]
assert len(meals) == 7 and decide(plan)==409
history=owner.get(base+"/api/assistant/history").json()
assert history[-1]["result"]["decision"]=="confirmed" and "proposalId" not in history[-1]["result"]
lists = owner.get(base+"/api/grocery-lists").json()["data"]
saved = owner.get(base+"/api/grocery-lists/"+str(lists[0]["grocery_list_id"])).json()["data"]["items"]
assert {i["ingredient_id"]:i["quantity"] for i in saved} == {i["ingredientId"]:i["quantity"] for i in plan["plan"]["shopping"]}
print("Revision and exact persisted shopping quantities passed")
print("Plan, ownership, CSRF, outage, concurrent and duplicate confirmation passed")
before = pantry()
add = tool("propose_action",kind="add",id=1,quantity=20)
assert decide(add, "cancel")==200 and decide(add)==409 and pantry()==before
batch = next(b for b in before if b["ingredient_id"]==1 and b["quantity"]>3 and b["status"]!="expired")
use = tool("propose_action",kind="use",id=batch["pantry_item_id"],quantity=1)
owner.post(base+"/pantry",headers=owner.headers,data={"action":"use","pantry_item_id":batch["pantry_item_id"],"quantity":1})
assert decide(use)==409
print("Cancel and stale preview rejection passed")
meal = next(m for m in meals if m["recipe_id"]==1)
cook = tool("propose_action",kind="cook",id=meal["plan_id"])
old = pantry()
assert decide(cook)==200 and decide(cook)==409
assert pantry()!=old
assert any(m["is_cooked"] for m in owner.get(url).json()["data"]["meals"])
print("Cooking confirmed once, stock deducted and meal updated")

cards=tool("recommend",filters={"required":["chicken"],"minKcal":400,"maxKcal":600})
assert cards["cards"][0]["recipe"]["recipe_id"]==5
compare=tool("compare_list",listId=2)
assert compare["comparison"]["stores"]
lid=owner.post(base+"/api/grocery-lists",headers=owner.headers).json()["data"]["listId"]
item=tool("propose_action",kind="list_add",id=lid,ingredientId=1,quantity=25)
assert decide(item)==200
assert owner.get(base+f"/api/grocery-lists/{lid}").json()["data"]["items"][0]["quantity"]==25
assert owner.request("DELETE",base+"/api/assistant/history",headers=owner.headers).status_code==200
assert owner.get(base+"/api/assistant/history").json()==[]
print("History isolation, context, cards, price comparison and clearing passed")
