$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    $files = @(git diff --cached --name-only --diff-filter=ACM)
    if ($LASTEXITCODE -ne 0) {
        throw 'Unable to read staged files. Run this inside the project Git repository.'
    }

    $blockedNames = @(
        '(^|/)\.env$',
        '(^|/)application-local\.ya?ml$',
        '(^|/)application-secret\.ya?ml$',
        '\.(pem|key|p12|jks)$'
    )
    $blocked = $files | Where-Object {
        $name = $_
        $blockedNames | Where-Object { $name -match $_ }
    }
    if ($blocked) {
        throw "Blocked sensitive file staged: $($blocked -join ', ')"
    }

    $patterns = @(
        '-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----',
        'AKIA[0-9A-Z]{16}',
        'sk-[A-Za-z0-9]{20,}',
        'gh[pousr]_[A-Za-z0-9]{30,}',
        '(?i)(password|passwd|secret|token)\s*[:=]\s*["''](?!change-me|replace-|example|dummy|test-|\$\{)[^"'']{16,}["'']'
    )

    $findings = @()
    foreach ($file in $files) {
        if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { continue }
        $content = git show ":$file"
        foreach ($pattern in $patterns) {
            if ($content -match $pattern) {
                $findings += "$file matches $pattern"
            }
        }
    }
    if ($findings) {
        throw "Potential secret detected:`n$($findings -join "`n")"
    }

    Write-Host 'Secret check passed.'
}
finally {
    Pop-Location
}

