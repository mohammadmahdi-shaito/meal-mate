# Meal Mate delivery plan

Approved for feature/agentic-ai starting at ba57652. Preserve existing data, Spring MVC, Thymeleaf, vanilla JS, Spring Security, JDBC, MariaDB, Maven and Docker Compose. No push, merge into main, destructive migrations, edits to unrelated work or live database testing. Complete each phase independently. See PROGRESS.md for the handover.

## Sequence and verification

1. [x] Professional Meal Mate branding. Remove the demonstration route, template, navigation and technical copy. Test existing forms, login, roles, CSRF, mobile layouts and route removal.
2. [x] Private FastAPI integration. Configurable function-calling LLM, bounded client, service authentication, error handling, assistant page, Compose and health checks. Mock provider success and outages.
3. [x] Scoped read tools. Spring resolves the user from a short-lived grant. Validate arguments, scope, expiry, untrusted data and limits. Test pantry, expiry, recipe, substitution, rescue and plan tools and denial paths.
4. [x] Recommendations. Add optional sourced metadata, deterministic multi-filter search, hard exclusions and transparent partial matches. Test missing data, restrictions and inactive recipes. Render linked cards.
5. [x] Weekly planning. Combine existing and requested meals, clarify ambiguity, fill slots, support revisions and show calendar and consolidated grocery preview. Test 600 g minus 400 g, date-sensitive stock, serving rounding, substitutions and no double use.
6. [x] Proposals. Only an authenticated browser confirmation can apply reviewed changes. Validate ownership, expiration, stale data, concurrency, rollback, idempotency, cancellation and refresh. Preserve inventory until actual cooking.
7. [x] Context and supporting tasks. Isolated persistent conversations, deletion, pantry actions, cooking, store prices, budget comparisons, source labels and follow-up refinements. Test across accounts and turns.
8. [x] Run regression, security, upgrade, browser and Docker integration tests. Document PowerShell, migrations, tools, architecture, production requirements, changed files and actual results.

## Design constraints

Browser → Spring → Python → authorized Spring tools → services → MariaDB. Python handles model communication, intent, context and bounded tool selection. No database credentials, user session cookies, arbitrary URLs, SQL, admin or confirmation tools. Spring owns resource authorization, all numerical results and persistence. Keep user data sent to providers minimal. Treat prompts, tool data and model output as untrusted. Never invent missing catalogue facts. Keep general answers separate from account results.

Existing schema has 14 tables, 6 views, 14 routines and 5 triggers. Use additive migrations and explicit grants, test upgrades on disposable copies. Account for implicit commits in existing cooking procedures and for today's stock in legacy feasibility functions. Preserve constraints, purchase and waste triggers. Test without paid API calls.

After each phase run automated checks, inspect staged changes for secrets, update both tracking files, commit locally only after verification and record what comes next. Use git log for exact commit IDs.
