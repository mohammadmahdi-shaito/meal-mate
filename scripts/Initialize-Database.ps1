param(
    [string]$MariaDb = "mariadb",
    [string]$Server = "127.0.0.1",
    [int]$Port = 3306,
    [string]$AdminUser = "root",
    [switch]$Demo
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
if (-not (Get-Command $MariaDb -ErrorAction SilentlyContinue)) { throw "MariaDB client not found. Set -MariaDb to the full path to mariadb.exe." }
# Prompt separately instead of placing the admin password on the command line.
Write-Host "Checking whether the database is empty. Enter the MariaDB administrator password."
$check = & $MariaDb --host=$Server --port=$Port --user=$AdminUser --password --batch --skip-column-names -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='pantry_db_enhanced';"
if ($LASTEXITCODE -ne 0) { throw "Could not connect to MariaDB." }
if ([int]($check | Select-Object -Last 1) -ne 0) { throw "Database already contains objects. Stopping to preserve existing data. See README for existing database instructions." }
function Import-Sql([string]$path) {
  Write-Host "Importing $path (enter MariaDB administrator password)"
  # SOURCE keeps multiline routines and DELIMITER commands intact on Windows.
  $source = $path.Replace("\","/")
  & $MariaDb --host=$Server --port=$Port --user=$AdminUser --password --abort-source-on-error -e "SOURCE $source"
  if ($LASTEXITCODE -ne 0) { throw "Database import failed. See error above. Do not rerun against a partial database." }
}
Import-Sql (Join-Path $root "db/init/01_schema_catalog.sql")
Import-Sql (Join-Path $root "db/migrate/02_recipe_metadata.sql")
Import-Sql (Join-Path $root "db/migrate/03_proposals.sql")
Import-Sql (Join-Path $root "db/migrate/04_history.sql")
if ($Demo) { Import-Sql (Join-Path $root "db/demo/02_demo.sql") }
Write-Host "Initialization complete. Create the restricted mealmate_app user and run db/app-grants.sql as documented in README.md."
