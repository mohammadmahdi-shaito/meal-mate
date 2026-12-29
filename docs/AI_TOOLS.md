# Assistant API and tool contracts

## Browser API

Sign in and obtain the CSRF token as described in [API.md](API.md). All endpoints below require the current Spring session. Use the returned CSRF header on every POST and DELETE. Assistant responses are JSON objects or arrays without the older data envelope.

| Method | Route | Behavior |
|---|---|---|
| POST | /api/assistant | Send {"message":"What expires soon?"} with 1–2000 characters |
| GET | /api/assistant/history | Last 30 owner-scoped turns, oldest first, with current proposal state |
| DELETE | /api/assistant/history | Clear this account's history and proposals, retain saved kitchen data |
| POST | /api/assistant/proposals/{uuid}/confirm | Revalidate and execute once. Returns status and optional listId |
| POST | /api/assistant/proposals/{uuid}/cancel | Cancel a pending preview |

A turn returns answer and optional cards, plan, comparison, action, proposalId and structured input for display and continuity. Plan includes scheduled meals with their individual requirements, removals, shopping items, a price estimate and budget status. Any input returned to the browser is informational. Decision endpoints take no client-supplied payload.

Expect 400 for invalid messages, 401 for missing session, 403 for invalid CSRF, 409 for unavailable, stale or consumed proposals, 429 for limits and 503 for unavailable provider or failed orchestration. Recheck current state before requesting another preview after an uncertain result.

## Private transport

Spring calls POST /turn on FastAPI with service bearer authentication, a message, recent context and a one-turn grant. GET /health only checks liveness. FastAPI calls POST /internal/ai/tools on Spring with service bearer authentication and the grant in X-Turn. A request has name and args fields only. Neither model nor browser supplies the grant. Configure the internal URLs on the servers only.

## Allowlist

| Name | Arguments and result |
|---|---|
| get_pantry | No arguments. Up to 200 batches, units and expiry |
| get_expiring_ingredients | days 1–30. Expiring batches |
| get_use_first_recipes | days 1–30. Waste-reduction ranking, substitute feasibility is tentative |
| search_recipes | query title prefix, up to 60 active results |
| get_recipe_details | recipeId and optional servings 1–100. Instructions, scaled need, stock, shortage and swaps |
| get_recipe_feasibility | Same input. Direct and estimated substitute feasibility for one meal today |
| get_substitutions | No arguments. Directed catalogue ratios |
| ingredients | No arguments. Shared names, IDs and base units |
| get_meal_plan | start and end inclusive ISO dates, maximum 32 days |
| recommend | filters and optional servings. Up to four exact or clearly labeled alternative cards |
| plan | Planning input below. Full preview stays in Spring. The model receives a compact summary |
| grocery_lists | No arguments. Owned list history |
| compare_list | listId and optional filters. Basket prices, delivery, potential substitutions and whole-pack savings |
| propose_action | kind and id, plus action-specific fields below. Preview only |

The authoritative Pydantic schemas are in ai-service/app/tools.py. Unknown tools and extra arguments are rejected. Account IDs, arbitrary URLs, SQL, role changes, confirmation and deletion of conversation history are never tool arguments.

### Recipe filters

Arrays of lowercase terms for required ingredients, exclude, allergies, diets, taste, cuisine and difficulty. Use optional inclusive minKcal, maxKcal, maxMinutes and pantryOnly. Values are per serving for kcal. Distinguish ingredient names from allergy classifications. Hard allergy and diet requests require verified free_of and diets labels. Matching does not infer cross-contamination or ingredient composition. Do not rely on AI for safety.

### Planning input

Example for seven dinners. Resolve IDs from the current catalogue before use.

~~~json
{
  "start":"2027-02-01","end":"2027-02-07",
  "slots":["dinner"],"servings":2,"filters":{},
  "requested":[1,5,6],"fixed":[],"remove":[],
  "reduceWaste":true,"allowSwaps":false,"createList":true
}
~~~

Choose future dates. slots fills open breakfast, lunch, dinner or snack slots each day. Use an empty slots array to avoid filling unrelated slots. fixed accepts objects with date, type and recipeId. Pin unchanged meals during a revision. remove takes owned uncooked plan IDs, for example to replace an occupied slot. avoidRecipes excludes IDs. budget is USD. preferCheap and reduceWaste adjust ranking. preferVegetarian is a soft preference only. Use filters.diets for a mandatory restriction. Ask for clarification when dates, servings, meals or hard constraints are unclear.

### Actions

- add uses an ingredient id, a positive quantity in base units and optional expiry.
- use takes a pantry batch id and quantity.
- expiry takes a batch id and ISO expiry date.
- list_add takes an active grocery list id, ingredientId and quantity for a new line.
- cook takes an uncooked owned meal plan id and optional allowSwaps. Inspect the preview before accepting any substitution.

A pending proposal is valid for 15 minutes from creation or until consumed, superseded or cleared. Price estimates and grocery previews are advisory. There is no purchase or checkout tool.
