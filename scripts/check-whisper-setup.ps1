param(
    [string]$WhisperDirectory = "C:\AI\whisper.cpp\bin",
    [string]$ModelPath = "C:\AI\whisper.cpp\models\ggml-base.bin",
    [string]$BaseUrl = "http://127.0.0.1:8081",
    [int]$Port = 8081
)

$ErrorActionPreference = "Continue"

function Write-Check {
    param(
        [bool]$Ok,
        [string]$Message
    )

    if ($Ok) {
        Write-Host "[OK] $Message"
    } else {
        Write-Host "[ERROR] $Message"
    }
}

$nvidia = Get-Command nvidia-smi -ErrorAction SilentlyContinue
if ($nvidia) {
    $nvidiaOutput = & nvidia-smi 2>$null
    Write-Check ($LASTEXITCODE -eq 0 -and ($nvidiaOutput -match "RTX 4060")) "NVIDIA RTX 4060 detected"
} else {
    Write-Check $false "nvidia-smi was not found"
}

$serverPath = Join-Path $WhisperDirectory "whisper-server.exe"
Write-Check (Test-Path -LiteralPath $serverPath) "whisper-server.exe found at $serverPath"
Write-Check (Test-Path -LiteralPath $ModelPath) "Multilingual Whisper model found at $ModelPath"

$listener = Get-NetTCPConnection -LocalAddress 127.0.0.1 -LocalPort $Port -ErrorAction SilentlyContinue |
    Select-Object -First 1

Write-Check (-not $listener) "Port $Port is available"

try {
    $health = Invoke-WebRequest -Uri "$BaseUrl/health" -Method Get -TimeoutSec 3 -UseBasicParsing
    Write-Check ($health.StatusCode -ge 200 -and $health.StatusCode -lt 300) "Whisper health route reachable at $BaseUrl/health"
} catch {
    Write-Check $false "Whisper server is not currently reachable at $BaseUrl/health"
}

try {
    $root = Invoke-WebRequest -Uri "$BaseUrl/" -Method Get -TimeoutSec 3 -UseBasicParsing
    Write-Check ($root.StatusCode -ge 200 -and $root.StatusCode -lt 300) "Whisper root page reachable at $BaseUrl/"
} catch {
    Write-Check $false "Whisper root page is not currently reachable at $BaseUrl/"
}
