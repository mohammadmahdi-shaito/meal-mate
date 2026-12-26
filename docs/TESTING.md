# Actual verification results

Verified in an isolated Linux test environment, Dec 21, 2026, with Java 21.0.13.1, Spring Boot 3.5.7 and MariaDB Server 11.4.5.

- All Java sources compiled for Java 21 with ECJ 3.42.0 (4 non-fatal warnings).
- 18 of 18 JUnit tests passed using the JUnit Platform Console. No failures or skipped tests.
- Fresh baseline schema and local demo data loaded successfully into MariaDB; 14 tables, 6 views, 14 routines (procedures/functions) and 5 triggers verified.
- The supplied dist/meal-mate.jar launched using only its bundled runtime libraries with the restricted DB user; the app connected to the real MariaDB server.
- 79 HTTP smoke assertions passed against that packaged launcher; zero failed. All core page routes returned HTTP 200 for authorized users. Tested auth, CSRF, role restrictions, cross-user resource isolation, actual stock mutation and cooking, grocery list creation from recipe and plan, purchase and waste triggers, price update, logout and lockout.
- Original CSS retained byte for byte. Server-rendered HTML inspected through HTTP; a headless Chromium launch failed because the browser binary was unavailable, so no screenshot comparison or full browser interaction/responsive verification was completed.
- The Maven Wrapper and POM are supplied; the full Maven build could not finish in this restricted network/JRE-only environment. Compilation/JUnit and execution used the resolved libraries directly. The separate prebuilt launcher was tested. Docker and Windows PowerShell were not available and their setup instructions are not OS-tested.
- This is functional smoke coverage, not exhaustive UI, performance, concurrency, or penetration testing. The two legacy list generation procedures were retained, but the application replaces their calls with a Java transaction using original database stock functions after reproduced legacy errors. See MIGRATION.md. Existing production data upgrade was not tested against a live user database.

## Reproduce checks

Run the JUnit tests with the Maven Wrapper as described in README. For an optional end-to-end smoke test, use a **fresh disposable demo database** and dev profile, set PORT=18080, start the application, install Python 3, then run:

```powershell
python scripts/smoke_test.py --disposable-demo
```

This test **modifies** inventory, recipes, store prices, meal plans and login records; it intentionally locks a demo user. Never run against real data or a reused demo database. Use the prebuilt launcher or a Maven-built application.

## Successful smoke assertions

- anonymous API denied
- login page renders
- sign in demo.1@mealmate.test
- login page renders
- sign in demo.admin@mealmate.test
- login page renders
- sign in demo.2@mealmate.test
- page /pantry
- page /recipes
- page /recipe?id=1
- page /recipe-new
- page /ingredients
- page /use-first
- page /week
- page /week?view=day
- page /lists
- page /stores
- page /waste
- page /security-demo
- page /security-demo?title=Hummus
- page /admin
- page /stores
- admin page denied to user
- missing CSRF denied
- GET /api/pantry
- pantry scoped
- GET /api/pantry/expiring?days=5
- GET /api/recipes
- GET /api/recipes/1
- GET /api/recipes/1/feasibility
- GET /api/recipes/1/missing
- GET /api/recipes/1/substitutes
- GET /api/use-first
- GET /api/waste
- GET /api/meal-plans?from=2026-12-21&to=2026-12-27
- GET /api/grocery-lists
- GET /api/grocery-lists/2/prices
- GET /api/grocery-lists/2
- GET /api/grocery-lists/2/prices
- POST /api/pantry
- form /pantry use
- GET /api/pantry
- cross-user pantry write rejected
- form /pantry use
- GET /api/pantry
- pantry quantity changed
- POST /api/grocery-lists
- POST /api/grocery-lists/7/items
- GET /api/pantry
- POST /api/grocery-lists/7/purchase
- GET /api/pantry
- purchase trigger added pantry batch
- POST /api/grocery-lists/7/items
- POST /api/meal-plans
- DELETE /api/meal-plans/9
- DELETE /api/meal-plans/9
- POST /api/grocery-lists/from-recipe
- POST /api/grocery-lists/from-plan
- create recipe form
- user cannot deactivate shared recipe
- admin can deactivate
- GET /api/waste
- recipe cooking redirects
- GET /api/waste
- cook procedure wrote cook history
- GET /api/waste
- form /pantry discard_expired
- GET /api/waste
- discard trigger records waste
- regular user price write denied
- admin price write
- GET /api/stores/1/prices
- price procedure persisted
- register session auto-login
- GET /api/pantry
- new user has empty pantry
- logout
- logged-out API denied
- 5 failures lock account
