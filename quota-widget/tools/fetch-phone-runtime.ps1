param([string]$Archive)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$version = 'rust-v0.170.0'
$entry = 'codex-app-server-aarch64-unknown-linux-musl'
$fileName = "$entry.tar.gz"
$expected = 'd2dd01b0d05aad2ef259fa56f8089fcf4e1f0f917fc310b79808d7d544833cc5'
$cache = Join-Path $project 'build/phone-runtime-cache'
$staging = Join-Path $cache 'extract'
$destination = Join-Path $project 'app/phone-runtime/arm64-v8a'

New-Item -ItemType Directory -Path $cache, $staging, $destination -Force | Out-Null
if (-not $Archive) {
    $Archive = Join-Path $cache $fileName
    $url = "https://github.com/openai/codex/releases/download/$version/$fileName"
    if (-not (Test-Path -LiteralPath $Archive) -or
        (Get-FileHash -Algorithm SHA256 -LiteralPath $Archive).Hash -ne $expected) {
        curl.exe --fail --location --output $Archive $url
        if ($LASTEXITCODE -ne 0) { throw 'Could not download the official Codex App Server.' }
    }
}
$resolvedArchive = (Resolve-Path -LiteralPath $Archive).Path
if ((Get-FileHash -Algorithm SHA256 -LiteralPath $resolvedArchive).Hash -ne $expected) {
    throw 'The archive does not match the official release SHA-256.'
}
tar.exe -xzf $resolvedArchive -C $staging $entry
if ($LASTEXITCODE -ne 0) { throw 'Could not extract the verified runtime.' }
Copy-Item -LiteralPath (Join-Path $staging $entry) -Destination (Join-Path $destination 'libquota_app_server.so') -Force
