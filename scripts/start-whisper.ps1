param(
    [string]$WhisperDirectory = "C:\AI\whisper.cpp\bin",
    [string]$ModelPath = "C:\AI\whisper.cpp\models\ggml-base.bin",
    [string]$HostAddress = "127.0.0.1",
    [int]$Port = 8081,
    [switch]$CpuOnly
)

$ErrorActionPreference = "Stop"

$serverPath = Join-Path $WhisperDirectory "whisper-server.exe"

if ($HostAddress -ne "127.0.0.1" -and $HostAddress -ne "localhost") {
    throw "Refusing to start Whisper on '$HostAddress'. Use 127.0.0.1 for local-only access."
}

if (-not (Test-Path -LiteralPath $serverPath)) {
    throw "whisper-server.exe was not found at: $serverPath"
}

if (-not (Test-Path -LiteralPath $ModelPath)) {
    throw "Whisper model was not found at: $ModelPath"
}

$arguments = @(
    "--host", $HostAddress,
    "--port", $Port,
    "--model", $ModelPath
)

if ($CpuOnly) {
    $arguments += "--no-gpu"
}

Write-Host "Starting whisper.cpp server on http://${HostAddress}:$Port"
Write-Host "Model: $ModelPath"
Write-Host "Transcription endpoint: /inference"
Write-Host "Health endpoint: /health"
Write-Host "Press Ctrl+C to stop."

& $serverPath @arguments
