# Windows PowerShell 5.1+; offline by default. Java prints RESULT and stops the server.
[CmdletBinding()]
param(
    [switch]$Online,
    [ValidateRange(1, 86400)] [int]$TimeoutSeconds = 720,
    # Private entry point used by selftest-online.ps1 so both modes share the same process cleanup.
    [switch]$ReturnExitCode
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$eula = Join-Path $root 'run\eula.txt'
$exitCode = 1
$child = $null
$started = $false

try {
    if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to JDK 25.' }
    if (-not $env:GRADLE_USER_HOME) { throw 'Set GRADLE_USER_HOME.' }
    if (-not $env:SCPMOD_GRADLE) { throw 'Set SCPMOD_GRADLE to the Gradle installation directory.' }
    $gradle = Join-Path $env:SCPMOD_GRADLE 'bin\gradle.bat'
    if (-not (Test-Path -LiteralPath $gradle -PathType Leaf)) { throw "Missing Gradle launcher: $gradle" }

    # Never create or change the developer's EULA. Reject absent or ambiguous consent.
    if (-not (Test-Path -LiteralPath $eula -PathType Leaf)) { throw "Missing existing EULA: $eula" }
    $entries = @(Get-Content -LiteralPath $eula | Where-Object { $_ -match '^\s*eula\b' })
    if ($entries.Count -ne 1 -or $entries[0] -cnotmatch '^\s*eula\s*=\s*true\s*$') {
        throw 'No unambiguous local EULA authorization. Self-test was not started.'
    }

    # This must match loom.runs.server.runDir in build.gradle. Never reuse a world or log.
    $runId = [guid]::NewGuid().ToString('N')
    $runDir = Join-Path $root "build\selftest\$runId"
    New-Item -ItemType Directory -Path $runDir | Out-Null
    Copy-Item -LiteralPath $eula -Destination (Join-Path $runDir 'eula.txt')
    @('server-ip=127.0.0.1', 'server-port=0') | Set-Content -LiteralPath (Join-Path $runDir 'server.properties') -Encoding Ascii
    $serverLog = Join-Path $runDir 'logs\latest.log'
    $consoleLog = Join-Path $runDir 'gradle.log'
    Write-Host "Self-test directory: $runDir"

    # Scope paths and output redirection to our own cmd.exe. No changes to caller env or jobs.
    $flags = '--no-daemon --console=plain'
    if (-not $Online) { $flags += ' --offline' }
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = $env:ComSpec
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $start.WorkingDirectory = $root
    $start.EnvironmentVariables['SCPMOD_TEST_LAUNCHER'] = $gradle
    $start.EnvironmentVariables['SCPMOD_TEST_OUTPUT'] = $consoleLog
    $start.Arguments = '/d /v:off /s /c ""%SCPMOD_TEST_LAUNCHER%" {0} -PscpmodSelftestId={1} runServer >"%SCPMOD_TEST_OUTPUT%" 2>&1"' -f $flags, $runId
    $child = New-Object System.Diagnostics.Process
    $child.StartInfo = $start
    $started = $child.Start()
    if (-not $started) { throw 'Failed to launch Gradle.' }

    # Wait for Java's server.halt(false) AND Gradle completion, even after RESULT PASS.
    $timer = [Diagnostics.Stopwatch]::StartNew()
    while (-not $child.WaitForExit(500)) {
        if ($timer.Elapsed.TotalSeconds -ge $TimeoutSeconds) {
            $exitCode = 124
            throw "Timed out after $TimeoutSeconds seconds. See $consoleLog"
        }
    }
    $gradleExit = $child.ExitCode
    $results = @()
    if (Test-Path -LiteralPath $serverLog -PathType Leaf) {
        foreach ($line in [IO.File]::ReadLines($serverLog)) {
            if ($line -cmatch '\[scpmod\]\[selftest\]\s+(.+)$') {
                $message = $Matches[1].TrimEnd()
                Write-Host $message
                if ($message -cmatch '^RESULT\b') { $results += $message }
            }
        }
    }
    if ($gradleExit -ne 0) {
        $exitCode = $gradleExit
        throw "Gradle failed (exit $gradleExit). See $consoleLog"
    }
    if ($results.Count -ne 1 -or $results[0] -cne 'RESULT PASS') {
        throw "Expected one RESULT PASS in this run's server log. See $serverLog and $consoleLog"
    }
    Write-Host 'ALL CHECKS PASSED'
    $exitCode = 0
} catch {
    [Console]::Error.WriteLine("[FAIL] $($_.Exception.Message)")
} finally {
    # On timeout or cancellation, target only the live process tree created above.
    if ($started -and -not $child.HasExited) {
        & "$env:SystemRoot\System32\taskkill.exe" /PID $child.Id /T /F | Out-Null
        if ($LASTEXITCODE -ne 0 -and -not $child.HasExited) {
            [Console]::Error.WriteLine("Failed to stop self-test tree (PID $($child.Id)).")
        }
    }
    if ($null -ne $child) { $child.Dispose() }
}
if ($ReturnExitCode) {
    $global:SCPMOD_SELFTEST_EXIT_CODE = $exitCode
    return
}
exit $exitCode
