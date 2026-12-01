$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    # core.quotepath escapes non-ASCII names, which Test-Path cannot resolve.
    # Disable quoting for this process so Chinese document names remain usable.
    $untrackedFiles = @(git -c core.quotepath=false ls-files --others --exclude-standard)
    $trackedFiles = @(git -c core.quotepath=false ls-files --cached)
    $scanFiles = @($trackedFiles + $untrackedFiles | Sort-Object -Unique)
    if ($LASTEXITCODE -ne 0) {
        throw 'Unable to read staged files. Run this inside the project Git repository.'
    }

    $blockedNames = @(
        '(^|/)\.env$',
        '(^|/)application-(local|secret)\.ya?ml$',
        '(^|/)github[^/]*token\.md$',
        '\.(local|pem|key|p12|jks)$',
        '\.(sqlite3?|db)$'
    )
    $blocked = $scanFiles | Where-Object {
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
    foreach ($file in $scanFiles) {
        if (-not (Test-Path -LiteralPath $file -PathType Leaf)) {
            # A tracked file may be deleted in the working tree. Its staged
            # deletion is harmless; only files with content need scanning.
            continue
        }
        $content = if ($file -in $trackedFiles) {
            # Read the index copy so a staged change is what gets checked.
            git show --no-textconv ":$file" 2>$null
        } else {
            Get-Content -LiteralPath $file -Raw
        }
        foreach ($pattern in $patterns) {
            if ($content -match $pattern) {
                $findings += "$file matches $pattern"
            }
        }
    }
    if ($findings) {
        throw "Potential secret detected:`n$($findings -join "`n")"
    }

    Write-Host "Secret check passed. Scanned $($scanFiles.Count) version-controlled candidates."
}
finally {
    Pop-Location
}

