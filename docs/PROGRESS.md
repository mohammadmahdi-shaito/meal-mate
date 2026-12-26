# Meal Mate handover

Read IMPLEMENTATION_PLAN.md first. The final phase entry supersedes earlier next steps. See CHANGES.md for file inventory and TESTING.md for reproduction. Work on feature/agentic-ai only. Use git status and git log --oneline ba57652..HEAD to reconcile phase commits. Never run scripts/smoke_test.py on user data. It changes stock, prices and login state.

Baseline clean at ba57652. Phase commits in order — d5c0b5a, 79bc840, 23796d5, a22c888, 91ee25c, 8a10fdb, 45f58c5 and the release commit containing this file. Baseline Maven test passed 18/18 on JDK 23 targeting release 21.

## Phase 1

Retained dark green and amber, improved navigation, forms and recipe cards. Removed demonstration and technical copy. Fixed Windows shell script CRLF startup failure. Maven package 18/18, node --check, 79/79 HTTP checks and Playwright Chrome at 1366 and 390 px passed on disposable MariaDB 12.3.3. Cleared inherited DB variables for fixture. Verify pinned 11.4 at final integration.

Next — Implement FastAPI bridge, bounded model client and assistant view. Phases 2–8 pending.

## Phase 2

Added private FastAPI with optional HTTPS provider, Spring client, per-account rate limits, timeouts, ephemeral grants, chat shell and separate Docker networks. Java 20/20, Python 2/2 (TestClient deprecation warning), JS syntax and Compose config passed. No live model tested. Grants require single Spring instance until shared state is configured.

Next — Implement narrow read callback using grant and service credentials. Phases 3–8 pending.

## Phase 3

Eight read tools use closed schemas, per-turn limits, service authentication and owner-bound callbacks. Only internal POST is exempt from browser CSRF. Java 22/22 and Python 4/4 passed including identity spoof rejection and mocked tool loop. Recheck end to end in phase 8.

Next — Add sourced catalogue metadata and ranked recommendation cards. Phases 4–8 pending.

## Phase 4

Migration 02 adds nullable recipe metadata with provenance, no inferred safety labels. Recommendations rank matching catalogue rows with explicit gaps, strict allergy, diet, exclusion and stock filters. Java 24/24, Python 4/4, JS syntax passed. Applied 02 with test grants to populated disposable database, 12 recipe rows and 8 accounts readable. Unknown metadata limits strict search.

Next — Implement chronological allocation, ranked planning, editable previews and shopping totals. Phases 5–8 pending.

## Phase 5

Inventory.java tracks dated batches using decimal per-meal rounding and shared swap balances. Manual weekly lists now check future expiry without optional swaps. Planner ranks chronologically, fills slots and supports pins and removals. Budget estimates use whole packs and delivery. Heuristic ranking does not guarantee globally lowest cost. Java 27/27, Python 5/5 and JS syntax passed including 600 g demand, 400 g stock, 200 g shortage, expiry, swaps, rounding and requested meals.

Next — Add transactional proposals, revalidation and confirmation. Phases 6–8 pending.

## Phase 6

Migration 03 introduces 15-minute owner-scoped proposals and sp_cook_confirmed using existing deduction routines inside the caller transaction. Locked serializable decisions compare rebuilt previews and consume a proposal once. Moved Docker grants to the end after an initialization test exposed ordering. Java 30/30 and Python 5/5 passed. scripts/assistant_test.py passed against Spring, FastAPI scripted provider and fresh MariaDB 11.4, including seven dinners, CSRF, outage, foreign, concurrent, duplicate, cancelled and stale decisions plus actual cooking. No real provider used.

Next — Persist per-owner history, support context revisions and price tools. Phases 7–8 pending.

## Phase 7

Migration 04 adds a single rolling thread per account, 30-day cleanup, clear control, last 30 turns shown and last four bounded turns shared. Supersede older pending plan previews. Added saved-list comparison, scaled requirements and whole-pack substitution savings. Java 32/32, Python 6/6, JS syntax passed. Integration on 11.4 verified separate histories, context, price tools, cards and clearing before final savings refinement. Rerun all in phase 8.

Next — Finish hardening, revision and rollback tests, Docker health checks, responsive UI and handover docs. Phase 8 pending.

## Phase 8

Verified the final three-service Compose stack on 127.0.0.1 port 18082 (8080 blocked), with a local Maven cache. Final Java 21 build passed 33 tests, Python 3.12 passed 8 mocked tests and the isolated 11.4 HTTP suite passed 79 checks. Browser tests at 390 and 1366 px, tool callbacks, revisions, list quantities, confirmation, cancellation, cooking, concurrency, forced rollback, expiry and migration counts passed. Added public deployment checklist, health checks, CSP, auth rate bounds and user-facing refinements. Reviewed phase diffs for credentials. No paid service, live user DB or public deployment used. Test servers stopped and test volumes retained. Details and caveats in TESTING.md.

Next — All eight phases implemented. Before release configure a trusted provider, review metadata, run live acceptance with consent, restore and rehearse migrations on a private staging copy, and complete the README production checklist. No push or merge authorized.

## Follow-up — Luna tool calling and service authentication

On feature/agentic-ai after 2c2b89d, investigated a generic assistant 503 despite healthy containers. Spring refused a matching service secret below the minimum length before it could send the request. FastAPI independently rejected the short credential with 401. Rotated only the service secret in the ignored local .env, preserving the 32-character minimum. The previous tool-enabled Chat Completions request independently returned 400 for the missing Luna reasoning setting.

The provider now selects reasoning_effort=none for GPT-6 Luna function calls, keeps temperature omitted and preserves 800 tokens per completion and 2,400 per turn. Null tool content is valid, incomplete calls and truncated replies fail safely. Spring and FastAPI log a separate request UUID with safe failure stages and statuses. See AI_ARCHITECTURE.md and TESTING.md.

Verification passed with 33 Java tests and 17 Python tests. One live browser prompt in an isolated demo project yielded three successful completions and six successful tool callbacks, three pantry-covered recipes and a seven-dinner preview with the requested recipes and six shopping lines. Cancellation left the plan empty. Removed the temporary containers and networks. No real account data was used in live tests.

Rebuilt only web and ai in the existing project. Verified matching filesystem layers with the tested images, all services healthy, login and AI health returning 200, missing auth rejected with 401 and invalid grant with 403. The original database container ID, database credentials and API key were preserved. No schema changes. The running DB password is supplied by the shell and differs from the .env fallback. Preserve the working shell environment when recreating services.

Next — Reload the application on loopback port 8081 and sign in again if the session expired. For further issues correlate sanitized request IDs. The production checklist from phase 8 still applies. Do not push or merge without authorization.
