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
    $primaryUrl = "https://dlcdn.apache.org/maven/maven-3/$mavenVersion/binaries/apache-maven-$mavenVersion-bin.zip"
    $archiveUrl = "https://archive.apache.org/dist/maven/maven-3/$mavenVersion/binaries/apache-maven-$mavenVersion-bin.zip"
    Write-Host "Local Maven not found. Downloading Apache Maven $mavenVersion..."
    New-Item -ItemType Directory -Path (Join-Path $root '.maven') -Force | Out-Null

    # Try primary CDN first, fall back to Apache archive if needed
    try {
        Write-Host "Downloading from $primaryUrl"
        Invoke-WebRequest -Uri $primaryUrl -OutFile $zipPath -ErrorAction Stop
    }
    catch {
        Write-Host "Primary download failed (status or network). Trying archive: $archiveUrl"
        Invoke-WebRequest -Uri $archiveUrl -OutFile $zipPath -ErrorAction Stop
    }

    Write-Host "Extracting Maven..."
    Expand-Archive -LiteralPath $zipPath -DestinationPath (Join-Path $root '.maven') -Force
    Remove-Item $zipPath -Force
}

$mvnCmd = Join-Path $mavenDir 'bin\mvn.cmd'
if (!(Test-Path $mvnCmd)) { Write-Error "mvn not found at $mvnCmd"; exit 1 }
# Check JAVA_HOME / java availability and provide clear guidance
if (-not $env:JAVA_HOME) {
    $javaCmd = Get-Command java -ErrorAction SilentlyContinue
    if ($null -eq $javaCmd) {
        Write-Error "JAVA_HOME is not set and 'java' is not on PATH. Please install a JDK (Java 17+ recommended) and set the JAVA_HOME environment variable. Example (Chocolatey): choco install temurinjdk -y"
        exit 1
    }
    else {
        Write-Host "JAVA_HOME is not set, but 'java' was found at: $($javaCmd.Path)"
        Write-Host "If you have a JDK installed, set JAVA_HOME for this session like:`n`$env:JAVA_HOME = 'C:\Path\To\Your\JDK'`n`$env:Path = `$env:JAVA_HOME + '\\bin;' + `$env:Path"
        Write-Host "Continuing to run Maven now (Maven may still require JAVA_HOME to be set to a JDK)."
    }
}

Write-Host "Starting backend using local Maven: $mvnCmd"
& $mvnCmd spring-boot:run
#mvn spring-boot:run
#cd .\chess-backend
#Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
#.\start-backend.ps1