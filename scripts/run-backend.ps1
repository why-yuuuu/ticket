param(
    [switch]$Demo
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'
if (-not (Test-Path -LiteralPath $envFile -PathType Leaf)) {
    if (-not $Demo) {
        throw 'Missing .env. Copy .env.example to .env and replace every placeholder first.'
    }
    Copy-Item -LiteralPath (Join-Path $root '.env.example') -Destination $envFile
    $mysqlPassword = [Convert]::ToBase64String(
        [byte[]](1..24 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 }))
    $redisPassword = [Convert]::ToBase64String(
        [byte[]](1..24 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 }))
    $content = Get-Content -LiteralPath $envFile -Raw
    $content = $content.Replace('MYSQL_PASSWORD=change-me', "MYSQL_PASSWORD=$mysqlPassword")
    $content = $content.Replace('MYSQL_ROOT_PASSWORD=change-me-root',
        "MYSQL_ROOT_PASSWORD=$mysqlPassword-root")
    $content = $content.Replace('REDIS_PASSWORD=change-me-redis',
        "REDIS_PASSWORD=$redisPassword")
    Set-Content -LiteralPath $envFile -Value $content -NoNewline
    Write-Host 'Created local .env from .env.example for demo mode.'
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

if (-not $env:JWT_SECRET -or $env:JWT_SECRET -match '^replace-') {
    if (-not $Demo) {
        throw 'JWT_SECRET must be configured outside demo mode.'
    }
    $bytes = [byte[]](1..48 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 })
    $env:JWT_SECRET = [Convert]::ToBase64String($bytes)
}
if (-not $env:PAYMENT_CALLBACK_SECRET -or $env:PAYMENT_CALLBACK_SECRET -match '^replace-') {
    if (-not $Demo) {
        throw 'PAYMENT_CALLBACK_SECRET must be configured outside demo mode.'
    }
    $bytes = [byte[]](1..48 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 })
    $env:PAYMENT_CALLBACK_SECRET = [Convert]::ToBase64String($bytes)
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
