<#
  Runs MAINTENIX with everything (database, Tomcat, Maven cache, logs) inside this project's .local folder.

    .\scripts\local.ps1 run          start the database and the application, Ctrl+C to stop both
    .\scripts\local.ps1 test         unit tests and database tests on a new isolated database
    .\scripts\local.ps1 new-demo     create a new demonstration database and use it from now on
    .\scripts\local.ps1 evaluate     repeat the experiment of docs/evaluation (about 5 minutes)
    .\scripts\local.ps1 stop         stop the local database

  The .local folder is ignored by Git. It was prepared on this computer and is not part of a fresh clone;
  see docs/INSTALLATION_GUIDE.md for a normal installation.
#>
param([Parameter(Position = 0)][ValidateSet('run', 'test', 'new-demo', 'evaluate', 'stop')][string]$Command = 'run')

$ErrorActionPreference = 'Stop'
$root = (Split-Path -Parent $PSScriptRoot).Replace('\', '/')
$local = "$root/.local"
$pgCtl = "$local/pg/dist/bin/pg_ctl.exe"
$driver = "$local/m2/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar"
$demoFile = "$local/demo-database.txt"
$server = 'jdbc:postgresql://127.0.0.1:5544/'

if (-not (Test-Path $pgCtl)) {
    throw "$local is missing. Follow docs/INSTALLATION_GUIDE.md instead."
}
Set-Location $root
$env:TMP = "$local/tmp"
$env:TEMP = "$local/tmp"
$env:JAVA_TOOL_OPTIONS = "-Duser.home=$local/home -Djava.io.tmpdir=$local/tmp -XX:-UsePerfData"

function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed with exit code $LASTEXITCODE" }
}

function Invoke-Maven([string[]]$Arguments) {
    Invoke-Checked 'mvn' (@('-B', '-ntp', '-s', "$local/settings.xml", '-gs', "$local/settings.xml",
        "-Dmaven.repo.local=$local/m2") + $Arguments)
}

function Test-Database { & $pgCtl -D "$local/pg/data" status | Out-Null; return $LASTEXITCODE -eq 0 }

function Start-Database {
    if (-not (Test-Database)) {
        Start-Process -FilePath $pgCtl -ArgumentList '-D', "`"$local/pg/data`"", '-l', "`"$local/logs/postgres.log`"", '-w', 'start' `
            -WindowStyle Hidden -Wait:$false
        for ($i = 0; $i -lt 30 -and -not (Test-Database); $i++) { Start-Sleep -Seconds 1 }
        Start-Sleep -Seconds 1
    }
}

function Stop-Database {
    if (Test-Database) { & $pgCtl -D "$local/pg/data" -m fast stop | Out-Null }
}

function New-Database([string]$Name, [string[]]$Scripts) {
    Invoke-Checked 'java' (@('-cp', $driver, 'scripts/LocalDb.java', 'create', $Name) + $Scripts)
}

function New-Demo {
    $name = 'maintenix_demo_' + (Get-Date -Format 'yyyyMMdd_HHmmss')
    New-Database $name @('database/schema.sql', 'database/sample-data.sql', 'database/sample-knowledge.sql')
    Set-Content -Path $demoFile -Value $name -Encoding Ascii
    Write-Output "Demonstration database: $name"
}

switch ($Command) {
    'stop' { Stop-Database; Write-Output 'Database stopped.' }
    'new-demo' { Start-Database; New-Demo }
    'test' {
        Start-Database
        $name = 'maintenix_phase1_it_' + (Get-Date -Format 'yyyyMMdd_HHmmss')
        $migrations = Get-ChildItem 'database/migrations/V*.sql' |
            Where-Object { [int]($_.Name -replace '^V(\d+)__.*$', '$1') -ge 5 } |
            Sort-Object { [int]($_.Name -replace '^V(\d+)__.*$', '$1') } | ForEach-Object { "database/migrations/$($_.Name)" }
        New-Database $name (@('database/test-pre-v4-schema.sql',
            'database/migrations/V4__phase1_concurrency_and_login_lockout.sql', 'database/test-v5-legacy-fixture.sql') + $migrations)
        $env:MAINTENIX_TEST_DB_URL = $server + $name
        $env:MAINTENIX_TEST_DB_USER = 'postgres'
        $env:MAINTENIX_TEST_DB_PASSWORD = 'local-only'
        Invoke-Maven @('-Ppostgres-integration', 'verify')
    }
    'evaluate' {
        Invoke-Maven @('-q', 'test-compile')
        $math = (Get-ChildItem "$local/m2/org/apache/commons/commons-math3" -Recurse -Filter 'commons-math3-3.6.1.jar').FullName
        Invoke-Checked 'java' @('-cp', "target/classes;target/test-classes;$math", 'evaluation.KnowledgeEvaluation', 'docs/evaluation')
    }
    'run' {
        Start-Database
        try {
            if (-not (Test-Path $demoFile)) { New-Demo }
            if (-not (Test-Path 'target/maintenix/WEB-INF/web.xml')) { Invoke-Maven @('package', '-DskipTests') }
            $env:MAINTENIX_DB_URL = $server + (Get-Content $demoFile -TotalCount 1)
            $env:MAINTENIX_DB_USER = 'postgres'
            $env:MAINTENIX_DB_PASSWORD = 'local-only'
            Write-Output 'Open http://127.0.0.1:8090/maintenix/  (Ctrl+C to stop)'
            $tomcat = "$local/tomcat"
            & java '-cp' "$tomcat/bin/bootstrap.jar;$tomcat/bin/tomcat-juli.jar" "-Dcatalina.home=$tomcat" `
                "-Dcatalina.base=$tomcat" 'org.apache.catalina.startup.Bootstrap' 'start'
        } finally {
            Stop-Database
        }
    }
}
