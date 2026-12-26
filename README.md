# Meal Mate — Pantry Planner (Spring Boot migration)

Migration of the COE418 Pantry Planner PHP backend to Java 21 / Spring Boot 3.5.7, preserving MariaDB, recipes, pantry, shopping logic and the original style. No PHP, XAMPP, Node, or separate frontend build is needed.

## Quick start — Windows, no Docker

### 1. Install requirements

- Java 21 (JDK for rebuilding; Java 21 runtime is sufficient for included prebuilt launcher).
- MariaDB Server 10.11 or 11.4 (tested with 11.4.5); install the MariaDB client too. Start the MariaDB Windows service. Default port 3306. The installer asks for an administrator password.
- PowerShell, browser. Internet needed for first Maven build, not for bundled prebuilt runtime.

Unzip the entire archive to C:\Projects\MealMate_SpringBoot or another normal directory. Open PowerShell in the folder containing pom.xml.

~~~powershell
java -version
mariadb --version
~~~

If a command is missing, add its installation's bin directory to PATH and reopen PowerShell. Verify that Java is version 21.

### 2. Initialize a NEW database (one time)

**If you already have the original project's database with user data, skip this and see Existing database below.** The initializer refuses schemas containing objects.

For a local demo:

~~~powershell
powershell -ExecutionPolicy Bypass -File .\scripts\Initialize-Database.ps1 -Demo
~~~

For a clean database with only built-in ingredients, recipes, substitutions and sample store prices, omit -Demo. The script prompts for your MariaDB administrator password when checking/importing. If the client is not on PATH (adjust installed version/path):

~~~powershell
powershell -ExecutionPolicy Bypass -File .\scripts\Initialize-Database.ps1 -MariaDb "C:\Program Files\MariaDB 11.4\bin\mariadb.exe" -Demo
~~~

The database name remains pantry_db_enhanced. If the import fails partway, inspect the error and restore a backup or create a separate empty database rather than rerunning blindly. The initializer never drops any tables.

### 3. Create the application DB account

Open the MariaDB client as administrator:

~~~powershell
mariadb -u root -p
~~~

At the SQL prompt (substitute your own unique long password; never use root as the web application user):

~~~sql
CREATE USER 'mealmate_app'@'localhost' IDENTIFIED BY 'REPLACE_WITH_YOUR_UNIQUE_PASSWORD';
SOURCE C:/Projects/MealMate_SpringBoot/db/app-grants.sql
EXIT;
~~~

Adjust the absolute path in SOURCE (forward slashes). The grants allow the needed reads, selected writes and routine execution, not schema changes. For remote hosting configure matching account/host, network restrictions and TLS.

### 4. Configure the Java application

In PowerShell, from the folder containing pom.xml:

~~~powershell
$env:DB_URL="jdbc:mariadb://localhost:3306/pantry_db_enhanced"
$env:DB_USER="mealmate_app"
$env:DB_PASSWORD=Read-Host "Enter the app database password"
# Only if you installed the optional demo data:
$env:SPRING_PROFILES_ACTIVE="dev"
~~~

For real-user mode remove dev (Remove-Item Env:SPRING_PROFILES_ACTIVE -ErrorAction SilentlyContinue). Runtime configuration does not embed database passwords.

### 5. Run the supplied prebuilt launcher

~~~powershell
java -jar .\dist\meal-mate.jar
~~~

Open http://localhost:8080. Leave the terminal open and press Ctrl+C to stop. Keep the JAR together with its sibling dist/lib directory.

If you installed demo SQL and enabled dev:

| Local account | Email | Password |
|---|---|---|
| Populated pantry | demo.1@mealmate.test | Pantry#2026 |
| Administrator | demo.admin@mealmate.test | Pantry#2026 |
| Another user | demo.2@mealmate.test | Pantry#2026 |

Fictional local-only data. Demo credentials are disabled outside dev. For real-user mode, use registration. To create an admin, an authorized DBA promotes a registered user through a database update; there is no public role-promotion endpoint.

### 6. Build from source or develop

Official Maven Wrapper scripts pin Maven 3.9.11. A Java **JDK** 21 is needed, not just a runtime. Set JAVA_HOME if necessary.

~~~powershell
.\mvnw.cmd -v
.\mvnw.cmd clean test
.\mvnw.cmd package
java -jar .\target\meal-mate-1.0.0.jar
~~~

Or run .\mvnw.cmd spring-boot:run with the same environment variables. The Maven build is configured to repackage a standalone JAR. The prebuilt dist/ launcher is a separate Java distribution that uses the bundled runtime libraries. Unit tests exercise validation and authorization without needing a live DB.

## Docker Compose alternative

Requires Docker Desktop with Compose and WSL2. Creates MariaDB and Spring Boot containers with persistent database volume, private DB access, and web access restricted to localhost.

~~~powershell
Copy-Item .env.example .env
notepad .env
~~~

Set both passwords to unique long secrets. For local demo only, set MEALMATE_DEMO=true and APP_PROFILE=dev before first start. Otherwise keep them false/blank.

~~~powershell
docker compose up --build
~~~

Open http://localhost:8080. Stop with docker compose down (retains data). Never use docker compose down -v unless you explicitly intend to delete the database volume. Initialization only runs against a fresh volume. Use a separate clean production environment. Inspect logs with docker compose logs web db. Docker was unavailable for live verification here.

## Existing database

1. Stop the old app. Back up original data using mariadb-dump with --routines --triggers --events.
2. Do NOT run db/original/01_schema.sql or the fresh initializer against an existing schema. Original SQL is archival (classroom examples include destructive SQL and demo credentials).
3. Confirm original enhanced schema (14 tables, 6 views, 14 routines, 5 triggers). Review and apply db/migrate/01_replace_procedures.sql as DBA against a backup/test copy. It replaces only the cooking procedure, not tables/rows. The two original grocery-generation procedures are retained; the Java service implements that flow transactionally because their legacy INSERT SELECT failed in the tested environment. DDL auto-commits.
4. Create a new restricted application account and grant permissions as above. Rotate legacy database credentials. Disable old demo users and stop legacy PHP hosting, especially security.php. The old known demo password does not work outside dev.
5. Set DB_URL, DB_USER, DB_PASSWORD and start the app.

## Troubleshooting

| Problem | Fix |
|---|---|
| Java not found or class version error | Install Java 21 and add bin to PATH. |
| Maven cannot find compiler | Install JDK 21, set JAVA_HOME. |
| Access denied for DB user | Check password, host grant, DB_USER, DB_URL. |
| Communications link failure | Start MariaDB and confirm port. |
| Unknown table or routine | Initialize empty DB or upgrade enhanced schema. |
| Demo login fails | Both demo seed and dev profile required. |
| Account temporarily locked | Wait 5 minutes after 5 failed attempts. |
| Port 8080 occupied | Stop other app or set $env:PORT="8081" and visit localhost:8081. |
| Maven download fails | Check internet/Maven Central, or use dist/ launcher. |
| Docker DB unhealthy | Check passwords and logs, do not delete populated volume. |

## Architecture

Browser (HTML, original CSS/JS, Thymeleaf) → Spring MVC controllers and authenticated REST API → KitchenService and Accounts (validation/ownership) → KitchenRepository and Db (parameterized JDBC) → MariaDB (views, functions, triggers, stored procedures).

Spring Security controls sessions, authentication, roles and CSRF. Future AI integration should use authenticated API endpoints with user authorization rather than give an LLM database credentials. No agent included.

See docs/API.md, docs/MIGRATION.md and docs/TESTING.md.

## Deployment boundary

This package targets localhost. Before public deployment enable HTTPS with reverse proxy, SECURE_COOKIE=true, production mode only, dedicated DB secrets, account/IP rate limiting and registration abuse controls, backups and security review. Sample prices and nutrition metadata are illustrative, not live data.
