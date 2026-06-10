$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Resolve-JavaCommand {
    param(
        [Parameter(Mandatory = $true)]
        [string]$CommandName
    )

    $command = Get-Command $CommandName -ErrorAction SilentlyContinue
    if ($command) {
        return $command.Source
    }

    if ($env:JAVA_HOME) {
        $binDir = Join-Path $env:JAVA_HOME 'bin'
        $candidate = Join-Path $binDir ($CommandName + '.exe')
        if (Test-Path $candidate) {
            return $candidate
        }
    }

    throw "$CommandName was not found. Install a JDK and make sure PATH or JAVA_HOME is configured."
}

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$buildScript = Join-Path $root 'build.ps1'
$classDir = Join-Path $root 'target\classes'

& powershell -ExecutionPolicy Bypass -File $buildScript
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$javaPath = Resolve-JavaCommand -CommandName 'java'
& $javaPath -cp $classDir Library --verify
exit $LASTEXITCODE
