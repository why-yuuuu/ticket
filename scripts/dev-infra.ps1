param(
    [switch]$Stop
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$dataDir = Join-Path $root '.local-mysql-data'
$baseDir = 'C:\Program Files\MySQL\MySQL Server 8.0'
$mysqld = Join-Path $baseDir 'bin\mysqld.exe'
$mysql = Join-Path $baseDir 'bin\mysql.exe'
$dbPassword = $env:DB_PASSWORD
$redisPassword = $env:REDIS_PASSWORD

if ([string]::IsNullOrWhiteSpace($dbPassword) -or [string]::IsNullOrWhiteSpace($redisPassword)) {
    throw 'Set DB_PASSWORD and REDIS_PASSWORD in the current PowerShell session before running this script.'
}
if ($dbPassword -match "['\\\r\n]" -or $redisPassword -match "['\\\r\n]") {
    throw 'Local development passwords must not contain quotes, backslashes, or newlines.'
}

if ($Stop) {
    Get-Process mysqld -ErrorAction SilentlyContinue |
        Where-Object { $_.Path -like "$baseDir*" } |
        Stop-Process -Force
    docker rm -f curtain-redis 2>$null | Out-Null
    Write-Host 'Local infrastructure stopped.'
    exit 0
}

if (-not (Test-Path $mysqld)) {
    throw "MySQL 8 was not found at $mysqld"
}
if (-not (Test-Path (Join-Path $dataDir 'mysql.ibd'))) {
    New-Item -ItemType Directory -Path $dataDir -Force | Out-Null
    $initInfo = New-Object System.Diagnostics.ProcessStartInfo
    $initInfo.FileName = $mysqld
    $initInfo.UseShellExecute = $false
    $initInfo.CreateNoWindow = $true
    $initInfo.Arguments = ''
    foreach ($arg in @('--no-defaults', "--basedir=$baseDir", "--datadir=$dataDir",
                        '--initialize-insecure')) {
        $initInfo.Arguments += ' "' + $arg.Replace('"', '\"') + '"'
    }
    $init = [System.Diagnostics.Process]::Start($initInfo)
    $init.WaitForExit()
    if ($init.ExitCode -ne 0) {
        throw "MySQL initialization failed with exit code $($init.ExitCode)"
    }
}
if (-not (Get-NetTCPConnection -State Listen -LocalPort 3307 -ErrorAction SilentlyContinue)) {
    # Start-Process joins an argument array into one string on Windows. Using
    # ArgumentList preserves paths containing spaces ("Program Files").
    $runInfo = New-Object System.Diagnostics.ProcessStartInfo
    $runInfo.FileName = $mysqld
    $runInfo.UseShellExecute = $false
    $runInfo.CreateNoWindow = $true
    $runInfo.Arguments = ''
    foreach ($arg in @('--no-defaults', "--basedir=$baseDir", "--datadir=$dataDir",
                        '--port=3307', '--bind-address=127.0.0.1', '--mysqlx=0')) {
        $runInfo.Arguments += ' "' + $arg.Replace('"', '\"') + '"'
    }
    [System.Diagnostics.Process]::Start($runInfo) | Out-Null
    $deadline = (Get-Date).AddSeconds(30)
    do {
        Start-Sleep -Seconds 1
        $ready = Get-NetTCPConnection -State Listen -LocalPort 3307 -ErrorAction SilentlyContinue
    } while (-not $ready -and (Get-Date) -lt $deadline)
    if (-not $ready) {
        Get-Content "$dataDir\stderr.log" -ErrorAction SilentlyContinue | Select-Object -Last 20
        throw 'MySQL did not start on port 3307.'
    }
}
& $mysql --protocol=TCP --host=127.0.0.1 --port=3307 --user=root -e @"
CREATE DATABASE IF NOT EXISTS curtain CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'curtain'@'%' IDENTIFIED BY '$dbPassword';
ALTER USER 'curtain'@'%' IDENTIFIED BY '$dbPassword';
GRANT ALL PRIVILEGES ON curtain.* TO 'curtain'@'%';
FLUSH PRIVILEGES;
"@

if (-not (docker ps --filter name=curtain-redis --format '{{.Names}}')) {
    docker run -d --name curtain-redis -p 6379:6379 redis:6.2.6 `
        redis-server --requirepass $redisPassword | Out-Null
}
Write-Host 'MySQL: 127.0.0.1:3307 (user: curtain, password from DB_PASSWORD)'
Write-Host 'Redis: 127.0.0.1:6379 (password from REDIS_PASSWORD)'

