param(
    [string]$Remote = 'origin',
    [string]$Branch = 'main'
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    $env:GCM_INTERACTIVE = 'Never'
    $env:GIT_TERMINAL_PROMPT = '0'

    $credentialInput = "protocol=https`nhost=github.com`n`n"
    $credential = $credentialInput |
        git -c credential.interactive=never credential fill 2>&1
    $hasStoredCredential = $LASTEXITCODE -eq 0 -and
        [bool]($credential | Select-String -Pattern '^username=\S') -and
        [bool]($credential | Select-String -Pattern '^password=\S')

    if ($hasStoredCredential) {
        git push $Remote "HEAD:$Branch"
        if ($LASTEXITCODE -eq 0) {
            return
        }
        Write-Host 'Stored Git credential was rejected; trying the local token file.'
    }

    $tokenFile = Join-Path $root 'github自动提交token.md'
    if (-not (Test-Path -LiteralPath $tokenFile -PathType Leaf)) {
        throw "No stored GitHub credential and local token file not found."
    }

    $tokenText = Get-Content -LiteralPath $tokenFile -Raw
    $tokenMatch = [regex]::Match($tokenText, '(?<![A-Za-z0-9])gh[pousr]_[A-Za-z0-9]{30,}')
    if (-not $tokenMatch.Success) {
        throw 'No valid GitHub token found in the local token file.'
    }

    $remoteUrl = git remote get-url $Remote
    if ($LASTEXITCODE -ne 0 -or
        $remoteUrl -notmatch '^https://github\.com/([^/]+)/([^/]+?)(?:\.git)?/?$') {
        throw "Remote $Remote is not a GitHub HTTPS remote."
    }

    $basicAuth = [Convert]::ToBase64String(
        [Text.Encoding]::ASCII.GetBytes("x-access-token:$($tokenMatch.Value)")
    )
    $env:GIT_CONFIG_COUNT = '1'
    $env:GIT_CONFIG_KEY_0 = 'http.extraheader'
    $env:GIT_CONFIG_VALUE_0 = "AUTHORIZATION: basic $basicAuth"
    try {
        git push "https://github.com/$($Matches[1])/$($Matches[2]).git" "HEAD:$Branch"
        if ($LASTEXITCODE -ne 0) {
            throw "git push failed with exit code $LASTEXITCODE"
        }
    }
    finally {
        Remove-Item Env:GIT_CONFIG_COUNT -ErrorAction SilentlyContinue
        Remove-Item Env:GIT_CONFIG_KEY_0 -ErrorAction SilentlyContinue
        Remove-Item Env:GIT_CONFIG_VALUE_0 -ErrorAction SilentlyContinue
    }
}
finally {
    Pop-Location
}
