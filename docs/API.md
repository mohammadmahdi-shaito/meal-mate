# Meal Mate REST API

Base URL http://localhost:8080. All API routes require a Spring Security session. User identity is taken from the authenticated session, never from a model-supplied user_id.

## Authentication

1. GET /login (retain session cookie, extract hidden _csrf).
2. POST /login as application/x-www-form-urlencoded with email, password, _csrf. Retain the session cookie and follow redirect to /pantry. Error redirects to /login?error.
3. GET /api/csrf returns data.headerName, data.token and data.parameterName. For POST/DELETE JSON, send the returned header with token and the same authenticated cookie. Refresh after login/session changes.
4. POST /logout with CSRF to destroy session.

Future agent service should obtain a user-authorized delegated identity through a separately designed integration; do not put user passwords in prompts. No public service key or JWT is implemented.

Responses: {"data":[...]} or {"data":{...}}. Service-level errors: {"error":"..."} with 400, 404 or 409. Security rejects unauthorized (401) and forbidden/missing CSRF (403) calls before controllers. Framework errors may use Spring's generic response.

| Method | Endpoint | Query/body (JSON for mutations) |
|---|---|---|
| GET | /api/pantry | Owned inventory |
| GET | /api/pantry/expiring?days=5 | 1–30 days |
| POST | /api/pantry | {"ingredientId":1,"quantity":100,"expiryDate":"2027-01-01"} (nullable date) |
| GET | /api/ingredients | Shared catalogue |
| GET | /api/substitutes | Substitute ratios |
| GET | /api/recipes?q=hum&ingredientId=1&withinGoal=false&cookable=true | optional filters |
| GET | /api/recipes/{id}?servings=2 | Recipe, need, stock, substitutes, feasibility |
| GET | /api/recipes/{id}/feasibility?servings=2 | Both feasibility booleans |
| GET | /api/recipes/{id}/missing?servings=2 | Need/have/missing per ingredient |
| GET | /api/recipes/{id}/substitutes | Ratios and available stock |
| GET | /api/use-first?days=5 | Ranked rescue |
| GET | /api/meal-plans?from=2027-01-01&to=2027-01-07 | max 32 days |
| POST | /api/meal-plans | {"date":"2027-01-01","mealType":"lunch","recipeId":1,"servings":2} |
| DELETE | /api/meal-plans/{id} | Remove owned meal |
| POST | /api/meal-plans/{id}/cook | Cook owned planned meal |
| GET | /api/grocery-lists | History |
| GET | /api/grocery-lists/{id} | Owned list and items |
| POST | /api/grocery-lists | Empty list |
| POST | /api/grocery-lists/from-recipe | {"recipeId":1,"servings":2} |
| POST | /api/grocery-lists/from-plan | {"from":"2027-01-01","to":"2027-01-07"} |
| POST | /api/grocery-lists/{id}/items | {"ingredientId":1,"quantity":200} |
| POST | /api/grocery-lists/{id}/purchase | {"ingredientId":1,"expiryDate":null} |
| GET | /api/grocery-lists/{id}/prices | Single-store and itemwise split estimates |
| GET | /api/stores | Catalogue |
| GET | /api/stores/{id}/prices | Price per pack and stock |
| GET | /api/waste | Owned waste summary |

A grocery generation call may return created=false/listId=null if no items are missing. Prices are sample/admin-entered values in USD. Comparison is not a purchase. Actual cook transaction is authoritative; substitute feasibility is a heuristic. Future agent writes should require user approval.
