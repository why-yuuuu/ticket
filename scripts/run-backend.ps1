param(
    [switch]$Demo
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'
if (-not (Test-Path -LiteralPath $envFile -PathType Leaf)) {
    throw 'Missing .env. Copy .env.example to .env and replace every placeholder first.'
}

Get-Content -LiteralPath $envFile | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        $name = $matches[1]
        $value = $matches[2].Trim()
        if (-not [Environment]::GetEnvironmentVariable($name, 'Process')) {
            Set-Item -Path ("Env:" + $name) -Value $value
        }
    }
}

if (-not $env:DB_URL) {
    $env:DB_URL = 'jdbc:mysql://localhost:3307/curtain?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC'
}
if (-not $env:DB_USERNAME) {
    $env:DB_USERNAME = $env:MYSQL_USER
}
if (-not $env:DB_PASSWORD) {
    $env:DB_PASSWORD = $env:MYSQL_PASSWORD
}
if ($Demo) {
    $env:DEMO_LOGIN_ENABLED = 'true'
}

Push-Location (Join-Path $root 'backend')
try {
    & .\mvnw.cmd spring-boot:run
}
finally {
    Pop-Location
}
