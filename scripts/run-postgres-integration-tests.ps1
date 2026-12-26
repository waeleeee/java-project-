$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$databaseUser = if ($env:MAINTENIX_TEST_DB_USER) { $env:MAINTENIX_TEST_DB_USER } else { 'postgres' }
$password = $null

if ($env:MAINTENIX_TEST_DB_PASSWORD) {
    $password = $env:MAINTENIX_TEST_DB_PASSWORD
} else {
    $securePassword = Read-Host 'PostgreSQL password (input is hidden)' -AsSecureString
    $password = (New-Object System.Net.NetworkCredential('', $securePassword)).Password
}

$databaseName = 'maintenix_phase1_it_' + (Get-Date -Format 'yyyyMMdd_HHmmss') + '_' + (Get-Random -Minimum 1000 -Maximum 9999)
$databaseUrl = 'jdbc:postgresql://localhost:5432/' + $databaseName
$psql = 'C:\Program Files\PostgreSQL\17\bin\psql.exe'
$pgDump = 'C:\Program Files\PostgreSQL\17\bin\pg_dump.exe'
$pgRestore = 'C:\Program Files\PostgreSQL\17\bin\pg_restore.exe'
$backupDirectory = Join-Path $env:USERPROFILE 'Documents\MAINTENIX-backups'
$backupPath = Join-Path $backupDirectory ($databaseName + '-before-v4.dump')

Write-Output "Using isolated integration database: $databaseName"
Write-Output "Pre-migration backup: $backupPath"

if (-not (Test-Path $psql) -or -not (Test-Path $pgDump) -or -not (Test-Path $pgRestore)) {
    throw 'PostgreSQL 17 command-line tools are required.'
}
New-Item -ItemType Directory -Path $backupDirectory -Force | Out-Null

$env:PGPASSWORD = $password
$env:MAINTENIX_TEST_DB_URL = $databaseUrl
$env:MAINTENIX_TEST_DB_USER = $databaseUser
$env:MAINTENIX_TEST_DB_PASSWORD = $password

try {
    $existing = & $psql --no-password --set ON_ERROR_STOP=1 --tuples-only --no-align `
        --host localhost --port 5432 --username $databaseUser --dbname postgres `
        --command "SELECT COUNT(*) FROM pg_database WHERE datname = '$databaseName';"
    if ($LASTEXITCODE -ne 0 -or ($existing | Out-String).Trim() -ne '0') {
        throw 'The new test database name is unavailable; refusing to overwrite any database.'
    }

    & $psql --no-password --set ON_ERROR_STOP=1 --host localhost --port 5432 `
        --username $databaseUser --dbname postgres `
        --command "CREATE DATABASE $databaseName WITH TEMPLATE template0;"
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not create the isolated integration-test database.'
    }

    & $psql --no-password --set ON_ERROR_STOP=1 --host localhost --port 5432 `
        --username $databaseUser --dbname $databaseName `
        --file (Join-Path $projectRoot 'database\schema.sql')
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not initialize the new integration-test database from schema.sql.'
    }

    & $psql --no-password --set ON_ERROR_STOP=1 --host localhost --port 5432 `
        --username $databaseUser --dbname $databaseName `
        --command 'BEGIN; DROP INDEX IF EXISTS idx_requests_sla_due_open; DROP INDEX IF EXISTS idx_interventions_schedule; ALTER TABLE interventions DROP CONSTRAINT IF EXISTS ck_interventions_estimated_duration; ALTER TABLE maintenance_requests DROP COLUMN IF EXISTS sla_alerted_at; ALTER TABLE maintenance_requests DROP COLUMN IF EXISTS sla_due_at; ALTER TABLE interventions DROP COLUMN IF EXISTS planned_end_date; ALTER TABLE interventions DROP COLUMN IF EXISTS estimated_duration_minutes; ALTER TABLE equipment DROP COLUMN IF EXISTS required_specialty; DROP TABLE IF EXISTS technician_unavailability; DELETE FROM application_settings WHERE setting_key LIKE ''sla_hours_%''; DROP INDEX IF EXISTS uq_interventions_one_active_per_request; ALTER TABLE maintenance_requests DROP COLUMN IF EXISTS version; ALTER TABLE interventions DROP COLUMN IF EXISTS version; DROP TABLE IF EXISTS login_attempts; COMMIT;'
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not prepare the fresh test database at the pre-V4 schema state.'
    }

    if (Test-Path $backupPath) {
        throw 'The test-database backup path already exists; refusing to overwrite it.'
    }
    & $pgDump --no-password --format=custom --host localhost --port 5432 `
        --username $databaseUser --file $backupPath $databaseName
    if ($LASTEXITCODE -ne 0) {
        throw 'Backup of the isolated test database failed; V4 was not applied.'
    }
    $backup = Get-Item $backupPath
    if ($backup.Length -lt 1024) {
        throw 'The isolated test-database backup is unexpectedly small; V4 was not applied.'
    }
    $archive = & $pgRestore --list $backupPath 2>&1
    if ($LASTEXITCODE -ne 0 -or @($archive | Where-Object { $_ -match '^\s*\d+;\s' }).Count -lt 1) {
        throw 'The isolated test-database backup is invalid; V4 was not applied.'
    }

    & $psql --no-password --single-transaction --set ON_ERROR_STOP=1 `
        --host localhost --port 5432 --username $databaseUser --dbname $databaseName `
        --file (Join-Path $projectRoot 'database\migrations\V4__phase1_concurrency_and_login_lockout.sql')
    if ($LASTEXITCODE -ne 0) {
        throw 'V4 failed to apply transactionally to the isolated integration-test database.'
    }

    & $psql --no-password --set ON_ERROR_STOP=1 --host localhost --port 5432 `
        --username $databaseUser --dbname $databaseName `
        --command "INSERT INTO roles(name) VALUES ('ADMIN'),('MANAGER'),('TECHNICIAN'),('EMPLOYEE') ON CONFLICT (name) DO NOTHING; INSERT INTO users(id,username,email,password,first_name,last_name,role) VALUES (9001,'v5-admin','v5-admin@example.test','test-only','Planning','Admin','ADMIN'),(9002,'v5-manager','v5-manager@example.test','test-only','Planning','Manager','MANAGER'),(9003,'v5-tech','v5-tech@example.test','test-only','Legacy','Technician','TECHNICIAN'),(9004,'v5-requester','v5-requester@example.test','test-only','Legacy','Requester','EMPLOYEE'); INSERT INTO equipment(id,name,status,location) VALUES (9001,'V5 overlap fixture','OPERATIONAL','Integration test'); INSERT INTO maintenance_requests(id,title,description,equipment_id,requester_id,priority,status,assigned_technician_id,version,created_at,updated_at) VALUES (9001,'V5 legacy critical','Legacy overlap fixture',9001,9004,'CRITICAL','ASSIGNED',9003,0,CURRENT_TIMESTAMP - INTERVAL '2 days',CURRENT_TIMESTAMP),(9002,'V5 legacy high','Legacy overlap fixture',9001,9004,'HIGH','ASSIGNED',9003,0,CURRENT_TIMESTAMP - INTERVAL '2 days',CURRENT_TIMESTAMP); INSERT INTO interventions(id,maintenance_request_id,technician_id,assigned_by_id,priority,scheduled_date,status,version) VALUES (9001,9001,9003,9002,'CRITICAL',CURRENT_TIMESTAMP + INTERVAL '2 days','ASSIGNED',0),(9002,9002,9003,9002,'HIGH',CURRENT_TIMESTAMP + INTERVAL '2 days 1 hour','ASSIGNED',0);"
    if ($LASTEXITCODE -ne 0) {
        throw 'Could not create V5 legacy-overlap fixtures in the isolated test database.'
    }

    & $psql --no-password --single-transaction --set ON_ERROR_STOP=1 `
        --host localhost --port 5432 --username $databaseUser --dbname $databaseName `
        --file (Join-Path $projectRoot 'database\migrations\V5__advanced_intervention_planning.sql')
    if ($LASTEXITCODE -ne 0) {
        throw 'V5 failed to apply transactionally to the isolated integration-test database.'
    }

    Push-Location $projectRoot
    try {
        & mvn -Ppostgres-integration verify
        if ($LASTEXITCODE -ne 0) {
            throw 'Maven PostgreSQL integration tests failed.'
        }
    } finally {
        Pop-Location
    }

    [PSCustomObject]@{
        TestDatabase = $databaseName
        TestDatabaseBackup = $backupPath
        BackupBytes = $backup.Length
        BackupValid = $true
        IntegrationTestsPassed = $true
        MigrationsApplied = 'V4,V5'
    }
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:MAINTENIX_TEST_DB_PASSWORD -ErrorAction SilentlyContinue
}
