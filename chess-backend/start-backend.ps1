#!/usr/bin/env pwsh
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

# Start the Spring Boot backend. If system 'mvn' is not available, download a local Maven into '.maven' and use it.
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Write-Host "Working dir: $root"

function Run-Maven($args) {
    Write-Host "Running: $args"
    & $args
}

# If 'mvn' exists on PATH, use it
if (Get-Command mvn -ErrorAction SilentlyContinue) {
    Write-Host "Using system Maven (mvn)"
    & mvn spring-boot:run
    exit $LASTEXITCODE
}

$mavenVersion = '3.9.5'
$mavenDir = Join-Path $root ".maven\apache-maven-$mavenVersion"
if (!(Test-Path $mavenDir)) {
    $zipPath = Join-Path $root ".maven\apache-maven-$mavenVersion-bin.zip"
    $url = "https://dlcdn.apache.org/maven/maven-3/$mavenVersion/binaries/apache-maven-$mavenVersion-bin.zip"
    Write-Host "Local Maven not found. Downloading Apache Maven $mavenVersion..."
    New-Item -ItemType Directory -Path (Join-Path $root '.maven') -Force | Out-Null
    Invoke-WebRequest -Uri $url -OutFile $zipPath
    Write-Host "Extracting Maven..."
    Expand-Archive -LiteralPath $zipPath -DestinationPath (Join-Path $root '.maven') -Force
    Remove-Item $zipPath -Force
}

$mvnCmd = Join-Path $mavenDir 'bin\mvn.cmd'
if (!(Test-Path $mvnCmd)) { Write-Error "mvn not found at $mvnCmd"; exit 1 }

Write-Host "Starting backend using local Maven: $mvnCmd"
& $mvnCmd spring-boot:run

