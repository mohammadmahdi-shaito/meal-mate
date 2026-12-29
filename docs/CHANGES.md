# Changed files

Compared with ba57652 on feature/agentic-ai.

## New (52)

- `.gitattributes`
- `ai-service/.dockerignore`
- `ai-service/Dockerfile`
- `ai-service/app/__init__.py`
- `ai-service/app/agent.py`
- `ai-service/app/config.py`
- `ai-service/app/conversation.py`
- `ai-service/app/main.py`
- `ai-service/app/provider.py`
- `ai-service/app/schemas.py`
- `ai-service/app/tools.py`
- `ai-service/requirements-test.txt`
- `ai-service/requirements.txt`
- `ai-service/tests/test_api.py`
- `ai-service/tests/test_context.py`
- `ai-service/tests/test_planning.py`
- `ai-service/tests/test_provider.py`
- `ai-service/tests/test_tools.py`
- `db/migrate/02_recipe_metadata.sql`
- `db/migrate/03_proposals.sql`
- `db/migrate/04_history.sql`
- `docker/Health.java`
- `docs/AI_ARCHITECTURE.md`
- `docs/AI_TOOLS.md`
- `docs/CHANGES.md`
- `docs/IMPLEMENTATION_PLAN.md`
- `docs/PROGRESS.md`
- `scripts/assistant_test.py`
- `scripts/browser_test.py`
- `scripts/mock_ai.py`
- `src/main/java/com/mealmate/ai/AssistantApi.java`
- `src/main/java/com/mealmate/ai/AssistantClient.java`
- `src/main/java/com/mealmate/ai/Basket.java`
- `src/main/java/com/mealmate/ai/Catalogue.java`
- `src/main/java/com/mealmate/ai/Conversation.java`
- `src/main/java/com/mealmate/ai/Planner.java`
- `src/main/java/com/mealmate/ai/Proposals.java`
- `src/main/java/com/mealmate/ai/Recommendations.java`
- `src/main/java/com/mealmate/ai/ToolApi.java`
- `src/main/java/com/mealmate/ai/TurnGrants.java`
- `src/main/java/com/mealmate/config/AbuseFilter.java`
- `src/main/java/com/mealmate/planning/Inventory.java`
- `src/main/resources/static/assistant.js`
- `src/main/resources/templates/assistant.html`
- `src/test/java/com/mealmate/ai/BasketTest.java`
- `src/test/java/com/mealmate/ai/CatalogueTest.java`
- `src/test/java/com/mealmate/ai/ConversationTest.java`
- `src/test/java/com/mealmate/ai/PlannerTest.java`
- `src/test/java/com/mealmate/ai/ProposalsTest.java`
- `src/test/java/com/mealmate/ai/ToolApiTest.java`
- `src/test/java/com/mealmate/ai/TurnGrantsTest.java`
- `src/test/java/com/mealmate/config/AbuseFilterTest.java`

## Modified (26)

- `.dockerignore`
- `.env.example`
- `.gitignore`
- `Dockerfile`
- `README.md`
- `compose.yaml`
- `db-grants-docker.sql`
- `db/app-grants.sql`
- `db/init/01_schema_catalog.sql`
- `docs/API.md`
- `docs/MIGRATION.md`
- `docs/TESTING.md`
- `scripts/Initialize-Database.ps1`
- `scripts/smoke_test.py`
- `src/main/java/com/mealmate/MealMateApplication.java`
- `src/main/java/com/mealmate/config/SecurityConfig.java`
- `src/main/java/com/mealmate/repository/KitchenRepository.java`
- `src/main/java/com/mealmate/service/Accounts.java`
- `src/main/java/com/mealmate/web/PageAdvice.java`
- `src/main/java/com/mealmate/web/PageController.java`
- `src/main/resources/application.yml`
- `src/main/resources/static/app.js`
- `src/main/resources/static/style.css`
- `src/main/resources/templates/layout.html`
- `src/main/resources/templates/login.html`
- `src/main/resources/templates/recipes.html`

## Removed (1)

- `src/main/resources/templates/security-demo.html`
