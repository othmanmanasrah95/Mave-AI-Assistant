param(
    [string]$PythonCommand = "python",
    [string]$DataDirectory = "C:\AI\piper\voices",
    [string]$Voice = "en_US-lessac-medium",
    [string]$HostAddress = "127.0.0.1",
    [int]$Port = 8082
)

$ErrorActionPreference = "Stop"

if ($HostAddress -ne "127.0.0.1" -and $HostAddress -ne "localhost") {
    throw "Refusing to bind Piper to '$HostAddress'. Use 127.0.0.1 for local-only access."
}

if (-not (Get-Command $PythonCommand -ErrorAction SilentlyContinue)) {
    throw "Python command was not found: $PythonCommand. Install Python 3.9+ and create a Piper virtual environment first."
}

if (-not (Test-Path -LiteralPath $DataDirectory)) {
    throw "Piper voice data directory was not found: $DataDirectory"
}

$voiceModel = Join-Path $DataDirectory "$Voice.onnx"
$voiceConfig = Join-Path $DataDirectory "$Voice.onnx.json"

if (-not (Test-Path -LiteralPath $voiceModel)) {
    throw "Piper voice model was not found: $voiceModel"
}

if (-not (Test-Path -LiteralPath $voiceConfig)) {
    throw "Piper voice metadata was not found: $voiceConfig"
}

& $PythonCommand -m pip show piper-tts *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Python package 'piper-tts' was not found. Install it with: python -m pip install `"piper-tts[http]`""
}

Write-Host "Starting Piper HTTP server..."
Write-Host "Voice: $Voice"
Write-Host "Data directory: $DataDirectory"
Write-Host "Health/info URL: http://$HostAddress`:$Port/info"
Write-Host "Voices URL: http://$HostAddress`:$Port/voices"
Write-Host "Synthesis URL: http://$HostAddress`:$Port/synthesize"

& $PythonCommand -m piper.http_server -m $Voice --data-dir $DataDirectory --host $HostAddress --port $Port
