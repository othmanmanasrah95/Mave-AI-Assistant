param(
    [string]$DestinationDirectory = "C:\AI\piper\voices",
    [ValidateSet("en_US-lessac-medium", "ar_JO-kareem-medium")]
    [string]$Voice = "en_US-lessac-medium"
)

$ErrorActionPreference = "Stop"

$voices = @{
    "en_US-lessac-medium" = @{
        ModelUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/en/en_US/lessac/medium/en_US-lessac-medium.onnx"
        ConfigUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/en/en_US/lessac/medium/en_US-lessac-medium.onnx.json"
        ModelMd5 = "2fc642b535197b6305c7c8f92dc8b24f"
        ConfigMd5 = "c1f2b7bddefe113f3255ff9ef234cfd3"
    }
    "ar_JO-kareem-medium" = @{
        ModelUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx"
        ConfigUrl = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx.json"
        ModelMd5 = "c0697df8a7fb180079cc5ac523f91a8e"
        ConfigMd5 = "dd70b31eb5a395907241b1e5367ace3a"
    }
}

function Download-Checked {
    param(
        [string]$Url,
        [string]$Destination,
        [string]$ExpectedMd5
    )

    if (Test-Path -LiteralPath $Destination) {
        throw "Refusing to overwrite existing file: $Destination"
    }

    Invoke-WebRequest -Uri $Url -OutFile $Destination
    $actualMd5 = (Get-FileHash -LiteralPath $Destination -Algorithm MD5).Hash.ToLowerInvariant()
    if ($actualMd5 -ne $ExpectedMd5) {
        Remove-Item -LiteralPath $Destination -Force
        throw "Checksum mismatch for $Destination. Expected $ExpectedMd5 but got $actualMd5."
    }
}

if (-not (Test-Path -LiteralPath $DestinationDirectory)) {
    New-Item -ItemType Directory -Path $DestinationDirectory | Out-Null
}

$selected = $voices[$Voice]
$modelPath = Join-Path $DestinationDirectory "$Voice.onnx"
$configPath = Join-Path $DestinationDirectory "$Voice.onnx.json"

Write-Host "Downloading $Voice model from official rhasspy/piper-voices Hugging Face repository..."
Download-Checked -Url $selected.ModelUrl -Destination $modelPath -ExpectedMd5 $selected.ModelMd5

Write-Host "Downloading $Voice metadata from official rhasspy/piper-voices Hugging Face repository..."
Download-Checked -Url $selected.ConfigUrl -Destination $configPath -ExpectedMd5 $selected.ConfigMd5

Write-Host "[OK] Downloaded and verified $Voice into $DestinationDirectory"
