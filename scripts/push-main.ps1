param(
    [string]$Remote = 'origin',
    [string]$Branch = 'main',
    [switch]$UseLocalToken
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    $env:GCM_INTERACTIVE = 'Never'
    $env:GIT_TERMINAL_PROMPT = '0'

    function Invoke-Push([string]$destination) {
        for ($attempt = 1; $attempt -le 3; $attempt++) {
            git push $destination "HEAD:$Branch"
            if ($LASTEXITCODE -eq 0) {
                return $true
            }
            if ($attempt -lt 3) {
                Start-Sleep -Seconds 2
            }
        }
        return $false
    }

    if (-not $UseLocalToken) {
        $credentialInput = "protocol=https`nhost=github.com`n`n"
        $credential = $credentialInput |
            git -c credential.interactive=never credential fill 2>&1
        $hasStoredCredential = $LASTEXITCODE -eq 0 -and
            [bool]($credential | Select-String -Pattern '^username=\S') -and
            [bool]($credential | Select-String -Pattern '^password=\S')

        if ($hasStoredCredential -and (Invoke-Push $Remote)) {
            return
        }
        Write-Host 'Stored Git credential could not push; trying the local token file.'
    }

    # Windows PowerShell 5.1 reads BOM-less UTF-8 scripts as ANSI, so avoid a
    # non-ASCII literal for the local token filename.
    $tokenFile = Get-ChildItem -LiteralPath $root -File |
        Where-Object { $_.Name -match '^github.*token\.md$' } |
        Select-Object -First 1
    if (-not $tokenFile) {
        throw "No stored GitHub credential and local token file not found."
    }

    $tokenText = Get-Content -LiteralPath $tokenFile.FullName -Raw
    $tokenMatch = [regex]::Match($tokenText, '(?<![A-Za-z0-9])gh[pousr]_[A-Za-z0-9]{30,}')
    if (-not $tokenMatch.Success) {
        throw 'No valid GitHub token found in the local token file.'
    }

    $remoteUrl = git remote get-url $Remote
    if ($LASTEXITCODE -ne 0 -or
        $remoteUrl -notmatch '^https://github\.com/([^/]+)/([^/]+?)(?:\.git)?/?$') {
        throw "Remote $Remote is not a GitHub HTTPS remote."
    }

    $owner = $Matches[1]
    $repositoryName = $Matches[2]
    $basicAuth = [Convert]::ToBase64String(
        [Text.Encoding]::ASCII.GetBytes("x-access-token:$($tokenMatch.Value)")
    )
    $env:GIT_CONFIG_COUNT = '1'
    $env:GIT_CONFIG_KEY_0 = 'http.extraheader'
    $env:GIT_CONFIG_VALUE_0 = "AUTHORIZATION: basic $basicAuth"
    try {
        if (-not (Invoke-Push "https://github.com/$owner/$repositoryName.git")) {
            throw 'git push failed after three attempts.'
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
