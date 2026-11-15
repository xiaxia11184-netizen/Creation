param(
    [string[]]$Tasks = @('testDebugUnitTest', 'assembleDebug')
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot

# VS Code may still carry the environment from before the toolchain was installed.
if (-not $env:JAVA_HOME) {
    $env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User')
}
if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = [Environment]::GetEnvironmentVariable('ANDROID_HOME', 'User')
}
if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    throw 'JDK is missing. Install JDK 17 and configure JAVA_HOME.'
}

$gradleArguments = @('--console=plain')
$proxySettings = Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Internet Settings'
if ($proxySettings.ProxyEnable -eq 1 -and $proxySettings.ProxyServer) {
    $proxyAddress = $proxySettings.ProxyServer
    if ($proxyAddress -match '(?:^|;)https?=([^;]+)') {
        $proxyAddress = $Matches[1]
    }
    if ($proxyAddress -notmatch '://') { $proxyAddress = 'http://' + $proxyAddress }
    $proxyUri = [Uri]$proxyAddress
    if ($proxyUri.Host -and $proxyUri.Port -gt 0) {
        $gradleArguments += @(
            "-Dhttp.proxyHost=$($proxyUri.Host)", "-Dhttp.proxyPort=$($proxyUri.Port)",
            "-Dhttps.proxyHost=$($proxyUri.Host)", "-Dhttps.proxyPort=$($proxyUri.Port)"
        )
    }
}

Push-Location $projectRoot
try {
    & .\gradlew.bat @gradleArguments @Tasks
    $buildExitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $buildExitCode
