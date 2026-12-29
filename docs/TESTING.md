# Verification and reproduction

## Local results on 2026-12-26

The baseline Maven suite passed 18 tests. The updated Docker build passed **33 Java tests** on JDK 21. The Python 3.12 suite passed **8 tests** using mocked model replies and mocked provider transport, with one Starlette TestClient deprecation warning. The local Windows JDK was 23, compiling to Java release 21. Maven also reported a Mockito agent warning and deprecated request matcher use.

| Scenario | Observed result |
|---|---|
| Existing application | 79 HTTP assertions passed on disposable MariaDB 11.4, including login, roles, ownership, purchase, cooking, waste and lockout |
| Branding and removal | Old route returned 404 after login. Chrome checked sign-in branding and absence of account hints |
| Requested weekly plan | Scripted tool calls included Hummus, Chicken Shawarma Wrap and Lentil Soup and filled seven dinners |
| Inventory | Unit tests verified shared 400 g rice across 600 g demand, date-specific expiry, ratios and rounding |
| List | Exact proposed shopping quantities matched committed list lines. Adding a new item required confirmation |
| Revision | A scripted follow-up retained the first three meals, changed later meals and invalidated the previous preview |
| Search | Combined calorie, ingredient, taste and preparation filters, unverified restrictions and alternatives tested |
| Confirmation | Cancel, stale preview, concurrent double submission, replay and one-time cooking verified |
| Isolation | Cross-user proposals and pantry edits rejected. The other account had separate history |
| Failure | Simulated provider failure returned 503. Missing credentials produced a friendly UI fallback. Request limit returned 429 |
| UI | Headless Chrome at 1366 and 390 px checked navigation, pages, serving controls, plan cards, reload and cancel |
| Deployment | Three Compose containers healthy on loopback port 18082. Database and AI networks were separate |
| Existing schema | Migrations 02–04 on a populated disposable baseline retained 7 accounts, 11 recipes, 44 batches and 8 meals |

Additional manual test on a disposable fixture only. An expired proposal was rejected. A temporary database trigger forced an exception on the final proposal status update after plan/list creation and after cooking. Both attempts rolled back, preserving pantry, plan, cooking counts and list state. After removing the test trigger both retries succeeded. No trigger used for fault injection is included in application SQL.

During the initial implementation no paid LLM call, public deployment, live price feed, real user database migration, independent penetration test, load test or exhaustive accessibility audit was performed. The scripted model demonstrates orchestration and persistence, not live natural-language quality. The Windows native MariaDB installer and standalone initialization path were not run. Docker Desktop build cache was warmed with existing Maven dependencies.

## Unit tests

~~~powershell
.\mvnw.cmd test
Set-Location ai-service
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements-test.txt
.\.venv\Scripts\python.exe -m pytest -q
~~~

## Integration tests with no paid provider

Use a **fresh, disposable** database and test environment. Never target an existing user installation. These scripts mutate inventory, create recipes, plans and lists, update sample prices and deliberately lock one fictional account. Check that ports 18080 and 18081 are free. Do not point any test at a production host.

1. Use an isolated MariaDB 11.4 server with the fresh initialization scripts from the README and optional dev fixture enabled. Run the restricted grants. Use a separate database server because the schema name is fixed. For Docker use a unique Compose project, a private temporary env file and a local test override exposing only the test database on a free loopback port. Remove inherited database variables before applying test credentials. Do not share volumes.
2. Install the Python test dependencies and Chrome. Install playwright in the same test virtual environment. In the repository root, configure AI_SERVICE_SECRET to the same random test-only value in both terminals. Use no real provider credentials.
3. Set SPRING_TOOL_URL=http://127.0.0.1:18080/internal/ai/tools in the Python terminal. Run the following from the root.

~~~powershell
.\ai-service\.venv\Scripts\python.exe scripts/mock_ai.py
~~~

4. Set DB_URL, DB_USER and DB_PASSWORD for the disposable fixture, PORT=18080, SPRING_PROFILES_ACTIVE=dev and AI_URL=http://127.0.0.1:18081 in the Spring terminal. Run the Maven-built application as in README.
5. From a third terminal run these commands once, in order. After failure inspect the fixture and start fresh when necessary.

~~~powershell
$python = ".\ai-service\.venv\Scripts\python.exe"
& $python scripts/assistant_test.py --disposable-demo
& $python scripts/browser_test.py --disposable-demo --mock-ai
& $python scripts/smoke_test.py --disposable-demo
~~~

The mock process replaces only the provider function and binds to loopback. No mock endpoint ships with the AI container. The HTTP scripts use the standard library. Stop the test services after verification. Preserve all user volumes.

## Live provider regression check

A follow-up run isolated the original HTTP 400 using the registered tools and a synthetic prompt. The same provider accepted the tool definitions with Luna's required reasoning setting. The corrected browser workflow used a fresh, isolated development fixture, the configured provider key and a single synthetic message. Three successful completions produced six successful authenticated callbacks, three fully pantry-covered recommendation cards, a seven-day dinner calendar including Hummus, Chicken Shawarma Wrap and Lentil Soup, and six shopping lines. The response was stored in the test history. No plan was saved before confirmation or after cancellation.

The updated Java 21 container build passed 33 tests. The Python 3.12 suite passed 17 tests with the TestClient deprecation warning. Coverage includes model-specific request parameters, omitted temperature, token bounds, null tool content, incomplete completions, short shared secrets and redaction of provider failures. The normal test commands above do not contact the provider.
