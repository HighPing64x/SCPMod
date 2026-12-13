# Online dependency-resolution entry point; proxy is supplied by Gradle user config/environment.
[CmdletBinding()]
param([ValidateRange(1, 86400)] [int]$TimeoutSeconds = 720)
$ErrorActionPreference = 'Stop'
$offlineScript = Join-Path $PSScriptRoot 'selftest.ps1'

# Dot-source the shared runner so Ctrl+C enters its finally block and kills only its own child tree.
. $offlineScript -Online -TimeoutSeconds $TimeoutSeconds -ReturnExitCode
$exitCode = if ($null -eq $global:SCPMOD_SELFTEST_EXIT_CODE) { 1 } else { [int]$global:SCPMOD_SELFTEST_EXIT_CODE }
Remove-Variable SCPMOD_SELFTEST_EXIT_CODE -Scope Global -ErrorAction SilentlyContinue
exit $exitCode
