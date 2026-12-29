"""Run only on the isolated local test server with a fresh dev fixture."""
import sys
import json
import datetime as dt
from playwright.sync_api import sync_playwright

if sys.argv[1:2] != ["--disposable-demo"]:
    raise SystemExit("Requires --disposable-demo")

with sync_playwright() as pw:
    browser = pw.chromium.launch(channel="chrome", headless=True)
    page = browser.new_page()
    page.set_default_timeout(12000)
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    base = "http://127.0.0.1:18080"
    page.goto(base + "/login")
    assert "Meal Mate" in page.title()
    assert "demo.admin" not in page.content()
    page.fill("#l-email", "demo.3@mealmate.test")
    page.fill("#l-pass", "Pantry#2026")
    page.locator('form[action="/login"] button').click()
    page.wait_for_url(base + "/pantry")
    for width in [1366, 390]:
        page.set_viewport_size({"width": width, "height": 850})
        for path in ["/pantry", "/recipes", "/recipe?id=1", "/week", "/lists", "/stores", "/waste", "/ingredients", "/use-first", "/recipe-new", "/assistant"]:
            response = page.goto(base + path)
            assert response.ok, (path, response.status)
            assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"), (width, path)
            if path == "/recipe?id=1":
                page.locator('[data-step="1"]').click()
                assert page.input_value("[data-serv-input]") == "5"
        if width < 600:
            page.locator("[data-toggle-nav]").click()
        page.locator('.nav a[href="/recipes"]').click()
        page.wait_for_url(base + "/recipes")
        page.locator(".recipe-card").first.wait_for()
    if "--mock-ai" in sys.argv:
        page.goto(base + "/assistant")
        start = dt.date.today()+dt.timedelta(days=50)
        data = {"name":"plan","args":{"start":str(start),"end":str(start+dt.timedelta(days=6)),
                "slots":["dinner"],"requested":[1,5,6],"servings":2,"filters":{}}}
        page.locator("[data-prompt]").first.click()
        assert page.input_value("#question")=="Plan my week"
        page.fill("#question",json.dumps(data))
        page.locator("#ask button").click()
        page.locator("#thread .day").first.wait_for(timeout=10000)
        assert page.locator("#thread .day").count() == 7
        for width in [390,1366]:
            page.set_viewport_size({"width":width, "height":850})
            assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1")
        page.reload()
        page.locator("#thread button",has_text="Cancel").last.click()
        page.get_by_text("Cancelled. No changes made.").wait_for()
    assert not errors, errors
    browser.close()
    print("Desktop and mobile checks passed")
