param(
    [string]$PythonCommand = "python",
    [string]$DataDirectory = "C:\AI\piper\voices",
    [string]$Voice = "en_US-lessac-medium",
    [string]$BaseUrl = "http://127.0.0.1:8082",
    [int]$Port = 8082,
    [switch]$RunSynthesisCheck
)

$ErrorActionPreference = "Continue"

function Write-Check {
    param([bool]$Ok, [string]$Message)
    if ($Ok) {
        Write-Host "[OK] $Message"
    }
    else {
        Write-Host "[ERROR] $Message"
    }
}

$pythonFound = [bool](Get-Command $PythonCommand -ErrorAction SilentlyContinue)
Write-Check $pythonFound "Python command available: $PythonCommand"

if ($pythonFound) {
    & $PythonCommand -m pip show piper-tts *> $null
    Write-Check ($LASTEXITCODE -eq 0) "Python package piper-tts is installed"
}

$dataDirFound = Test-Path -LiteralPath $DataDirectory
Write-Check $dataDirFound "Piper voice data directory found: $DataDirectory"

$voiceModel = Join-Path $DataDirectory "$Voice.onnx"
$voiceConfig = Join-Path $DataDirectory "$Voice.onnx.json"
Write-Check (Test-Path -LiteralPath $voiceModel) "Voice model found: $voiceModel"
Write-Check (Test-Path -LiteralPath $voiceConfig) "Voice metadata found: $voiceConfig"

$portBusy = $false
try {
    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Parse("127.0.0.1"), $Port)
    $listener.Start()
    $listener.Stop()
}
catch {
    $portBusy = $true
}
Write-Check (-not $portBusy) "Port $Port is available for a new Piper process"

try {
    $info = Invoke-WebRequest -Uri "$BaseUrl/info" -Method Get -TimeoutSec 3
    Write-Check ($info.StatusCode -ge 200 -and $info.StatusCode -lt 300) "Piper info endpoint reachable: $BaseUrl/info"
}
catch {
    Write-Check $false "Piper info endpoint is not reachable: $BaseUrl/info"
}

try {
    $voices = Invoke-WebRequest -Uri "$BaseUrl/voices" -Method Get -TimeoutSec 3
    Write-Check ($voices.StatusCode -ge 200 -and $voices.StatusCode -lt 300) "Piper voices endpoint reachable: $BaseUrl/voices"
}
catch {
    Write-Check $false "Piper voices endpoint is not reachable: $BaseUrl/voices"
}

if ($RunSynthesisCheck) {
    $tempFile = Join-Path ([System.IO.Path]::GetTempPath()) ("mave-piper-check-" + [System.Guid]::NewGuid() + ".wav")
    try {
        $body = @{ text = "Mave Piper setup check."; voice = $Voice } | ConvertTo-Json
        Invoke-WebRequest -Uri "$BaseUrl/synthesize" -Method Post -ContentType "application/json" -Body $body -OutFile $tempFile -TimeoutSec 15
        $bytes = [System.IO.File]::ReadAllBytes($tempFile)
        $isWav = $bytes.Length -ge 12 -and [char]$bytes[0] -eq 'R' -and [char]$bytes[1] -eq 'I' -and [char]$bytes[2] -eq 'F' -and [char]$bytes[3] -eq 'F' -and [char]$bytes[8] -eq 'W' -and [char]$bytes[9] -eq 'A' -and [char]$bytes[10] -eq 'V' -and [char]$bytes[11] -eq 'E'
        Write-Check $isWav "Piper synthesis endpoint returned WAV audio"
    }
    catch {
        Write-Check $false "Piper synthesis endpoint did not return valid WAV audio"
    }
    finally {
        if (Test-Path -LiteralPath $tempFile) {
            Remove-Item -LiteralPath $tempFile -Force
        }
    }
}
else {
    Write-Host "[INFO] Synthesis check skipped. Add -RunSynthesisCheck to generate a temporary WAV and validate it."
}
