# Meal Mate

Track pantry batches, plan meals, use ingredients before they expire and compare grocery baskets. The optional assistant creates reviewable meal plans from your catalogue and pantry.

Java 21, Spring Boot 3.5.7, Spring Security, JDBC, Thymeleaf, MariaDB 11.4 and Python 3.12 with FastAPI. No frontend build is required.

## Quick start with Docker Desktop and Windows PowerShell

For a **new local installation**, open PowerShell at the repository root. For existing data read the upgrade section first. Shell environment variables take precedence over values in .env.

~~~powershell
if (!(Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
~~~

Replace both database placeholders with different long random secrets. Set AI_SERVICE_SECRET to another random value of at least 32 characters. Generate a new value for each secret with the following PowerShell command.

~~~powershell
[guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N")
~~~

For the assistant, configure LLM_MODEL, LLM_API_KEY and LLM_BASE_URL for a trusted HTTPS Chat Completions endpoint supporting structured tool calls and max_completion_tokens. LLM_PROVIDER selects the openai-compatible adapter. The default base URL is https://api.openai.com/v1. Leave credentials empty to use the core application without AI. Sending a message with a live key may incur provider charges.

Keep MEALMATE_DEMO=false and APP_PROFILE empty for normal use. For a separate fictional development installation only, enable the demo flag and set APP_PROFILE=dev **before** creating a new volume. Never enable this profile for real users.

~~~powershell
docker compose config --quiet
docker compose up --build -d --wait
docker compose ps
~~~

Open [Meal Mate](http://127.0.0.1:8080) and register. If the port is busy, set WEB_PORT=18082 in .env and use [the alternate address](http://127.0.0.1:18082). All containers default to UTC. Choose a common IANA APP_TIMEZONE for your deployment. Only Spring publishes a loopback port. The AI service and MariaDB have separate networks.

~~~powershell
docker compose logs --tail 80 web ai db
docker compose down
~~~

Stopping retains the data volume. Never remove a populated volume. Changing DB_PASSWORD after initialization does not rotate the stored database password.

## Existing installation

1. Stop application writes. Back up the database including routines, triggers and events. Verify you can restore to an isolated test instance.
2. Confirm the existing enhanced schema and database name pantry_db_enhanced. Do not use the fresh initializer or import the catalogue again. For older installations review db/migrate/01_replace_procedures.sql and [migration notes](docs/MIGRATION.md).
3. As a DBA, use the MariaDB client to source these files in order. Use actual absolute paths. Do this first on the restored copy. The scripts create new tables and a procedure. DDL can auto-commit.

~~~sql
SOURCE C:/Projects/meal-mate/db/migrate/02_recipe_metadata.sql
SOURCE C:/Projects/meal-mate/db/migrate/03_proposals.sql
SOURCE C:/Projects/meal-mate/db/migrate/04_history.sql
SOURCE C:/Projects/meal-mate/db/app-grants.sql
~~~

The final file targets mealmate_app at localhost. Substitute db-grants-docker.sql for the private Docker account at %. Review and adjust host grants for other environments. Existing Compose volumes do not rerun initialization. Verify counts and access, then start the updated services. Roll back code separately and keep additive tables intact. Restore a tested backup if data recovery is needed.

## Windows development without Docker

Install JDK 21, MariaDB with client, and Python 3.12. For an **empty database only**, use the initializer. It refuses schemas containing tables.

~~~powershell
powershell -ExecutionPolicy Bypass -File .\scripts\Initialize-Database.ps1
mariadb -u root -p
~~~

Create the restricted account once in MariaDB using a unique password. Adjust the path.

~~~sql
CREATE USER 'mealmate_app'@'localhost' IDENTIFIED BY 'REPLACE_WITH_UNIQUE_SECRET';
SOURCE C:/Projects/meal-mate/db/app-grants.sql
EXIT;
~~~

Set environment variables in each terminal. The local processes do not automatically read .env. Use the same high-entropy AI_SERVICE_SECRET in both. For Spring run the following in the first terminal.

~~~powershell
$env:DB_URL = "jdbc:mariadb://localhost:3306/pantry_db_enhanced"
$env:DB_USER = "mealmate_app"
function Read-MealMateSecret($label) {
    [System.Net.NetworkCredential]::new("",(Read-Host $label -AsSecureString)).Password
}
$env:DB_PASSWORD = Read-MealMateSecret "Database password"
$env:AI_SERVICE_SECRET = Read-MealMateSecret "Service secret"
.\mvnw.cmd package
java -jar .\target\meal-mate-1.0.0.jar
~~~

In the second terminal, set the provider model, service secret and API key. Replace credentials using your secret manager or masked prompts.

~~~powershell
Set-Location ai-service
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
$env:SPRING_TOOL_URL = "http://127.0.0.1:8080/internal/ai/tools"
$env:LLM_MODEL = Read-Host "Model name"
$env:AI_SERVICE_SECRET = [System.Net.NetworkCredential]::new("",(Read-Host "Service secret" -AsSecureString)).Password
$env:LLM_API_KEY = [System.Net.NetworkCredential]::new("",(Read-Host "Provider key" -AsSecureString)).Password
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000 --no-access-log
~~~

## Operating boundaries

- The catalogue contains sample nutrition and prices. Preparation, taste and safety metadata may be unknown. Review ingredient labels and substitutions. The assistant cannot certify dietary or medical safety.
- Planning simulates stock. Confirming a plan saves meals and an optional list. Only cooking consumes stock. Editing a saved plan does not rewrite previously purchased groceries.
- The web, database and AI health checks test service availability. They do not spend provider credits or certify model compatibility.
- Before public exposure, configure TLS reverse proxy, SECURE_COOKIE=true, private tool routing, trusted proxy limits, strong secret storage and rotation, production database grants, backups and restore drills. Verify privacy notices, retention, provider processing terms and user consent. Run a dependency and security assessment. Do not expose /internal/ to public traffic.
- This configuration targets one web instance. Distributed deployments need shared sessions, grants and quotas. The model may misinterpret requests. Review every proposed change.

See [architecture](docs/AI_ARCHITECTURE.md), [tools](docs/AI_TOOLS.md), [API](docs/API.md), [testing](docs/TESTING.md), [changed files](docs/CHANGES.md), [plan](docs/IMPLEMENTATION_PLAN.md) and [handover](docs/PROGRESS.md).
