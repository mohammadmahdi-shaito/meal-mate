# Migration report

| Original PHP page | Spring route | Migrated behavior |
|---|---|---|
| index.php, logout.php | /login, /register, /logout | bcrypt, registration, login audit, lockout, sessions |
| pantry.php | /pantry | batch add/use/edit/discard, expiry stats, recipe readiness, filtering/sorting |
| recipes.php | /recipes | search, ingredient/goal/cookable filters, shared soft delete (admin only) |
| recipe.php | /recipe | quantity scaling, need/have/missing, nutrition and instructions, cook, substitutions, list generation |
| recipe_new.php | /recipe-new | dynamic ingredient rows, transactional creation |
| ingredients.php | /ingredients | catalogue, usage, units, substitutes, add |
| use_first.php | /use-first | ranked expiry rescue and cook |
| week.php | /week | day/week, add/remove/cook, calorie totals, grocery list |
| lists.php | /lists | history, create/archive, add/remove/purchase, costs |
| stores.php | /stores | availability, pack prices, admin edits |
| waste.php | /waste | stats and charts, logged waste, expiry risk |
| admin.php | /admin | accounts and login audit |
| security.php | /security-demo | safe fictional simulation instead of real injection |

CSS is byte-identical to the original. Thymeleaf recreates the original layout/classes, inline icons, page structure and responsive UI. JS retains page swapping, filters, sorting, scaler, rows, modal confirmations and toasts, adapted for Spring URLs. Some labels, date formatting and empty states differ, not a guaranteed pixel-perfect reproduction. Brand remains Pantry Planner as in original.

## Database changes

- All 14 tables, 6 views, 14 routines, 5 triggers and constraints retained. No JPA schema auto-generation, no PostgreSQL.
- New fresh initialization omits database/table drops, demo injection, report queries and transaction demonstration mutations. Separates catalogue from fictional demo accounts/history. Archived list is populated before archive to preserve existing trigger.
- Legacy SQL in db/original is archival only, including intentionally insecure course snippets. Do not execute original resets on real data.
- The original two grocery-generation procedures returned a null list ID during INSERT SELECT on the tested MariaDB server. They are retained for archival/compatibility; the application instead performs the same missing-quantity SQL and inserts list/items with JDBC generated keys inside one Spring transaction. It reuses fn_missing_qty and fn_usable_stock. The cook procedure adds a locked planned-meal ownership/status check before consuming ingredients; db/migrate replaces only that procedure.
- Individual store basket prices use original routine. Itemwise split estimates include delivery once per selected store and label incompleteness; not an exact global optimization.
- Weekly grocery calculation uses stock usable today rather than date-by-date reservations. Substitute feasibility can overestimate shared substitutes; actual atomic cook procedure validates and rolls back on shortage.
- Spring JDBC selected rather than duplicating SQL logic with JPA.

## Security

Spring Security authentication and role gates, bcrypt, session ID rotation, POST-only logout, CSRF on forms and REST actions, HttpOnly/SameSite cookie defaults, localhost binding, environment secrets, reduced grants, parameterized SQL, input validation, sanitized error messages and ownership checks. Demo accounts isolated to dev and classroom security page is a safe simulation. Third-party security review and deployment-level rate limiting still needed.

## AI preparation

Read and write authenticated REST routes for pantry, expiry, feasibility, substitutions, shopping lists, meal plans and prices. No agent implemented. Future service needs proper delegated authentication and human approval for writes.
