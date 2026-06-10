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
$sourceDir = Join-Path $root 'src\main\java'
$resourceDir = Join-Path $root 'src\main\resources'
$targetDir = Join-Path $root 'target'
$classDir = Join-Path $targetDir 'classes'
$javacPath = Resolve-JavaCommand -CommandName 'javac'

if (-not (Test-Path $sourceDir)) {
    throw 'The source directory src/main/java was not found.'
}

if (Test-Path $classDir) {
    Remove-Item $classDir -Recurse -Force
}

New-Item -ItemType Directory -Path $classDir -Force | Out-Null

$javaFiles = Get-ChildItem -Path $sourceDir -Recurse -Filter *.java -File |
    Sort-Object FullName |
    ForEach-Object { $_.FullName }

if (-not $javaFiles -or $javaFiles.Count -eq 0) {
    throw 'No Java source files were found to compile.'
}

& $javacPath -encoding GBK -d $classDir $javaFiles
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

if (Test-Path $resourceDir) {
    Copy-Item -Path (Join-Path $resourceDir '*') -Destination $classDir -Recurse -Force
}

exit 0
