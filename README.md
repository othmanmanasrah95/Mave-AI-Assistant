# mave-assistant

`mave-assistant` is a Java 21 Spring Boot backend for a modular AI assistant. Phase 1 provides a text-only REST API with configurable AI provider routing, in-memory conversation history, validation, error handling, provider status, and health endpoints.

The default provider is local Ollama. Anthropic Claude can be selected through configuration when an API key is available.

Current local server port: `5002`.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [API Reference](docs/API.md)
- [Configuration](docs/CONFIGURATION.md)
- [Development Guide](docs/DEVELOPMENT.md)
- [Roadmap](docs/ROADMAP.md)

## Requirements

- Java 21
- Maven wrapper included in this repository
- Ollama for the default local provider
- Optional: Anthropic API key for Claude

## Phase 1 scope

Implemented:

- Text chat endpoint
- Ollama integration
- Anthropic Claude integration
- Configuration-based provider selection
- In-memory conversation history
- Request validation
- Consistent API error responses
- Provider information endpoint
- Assistant health endpoint
- Spring Boot Actuator health

Out of scope for Phase 1:

- Microphone capture
- Audio upload
- Speech-to-text
- Text-to-speech
- Wake-word detection
- Database storage
- Authentication
- Operating-system commands
- File access
- Shell command execution
- RAG or vector databases
- Autonomous agents
- Frontend UI

## Configure Ollama

Install Ollama from <https://ollama.com/download>.

Start Ollama:

```bash
ollama serve
```

Download the default local model:

```bash
ollama pull qwen3:4b
```

Start the application on Windows:

```bash
mvnw.cmd spring-boot:run
```

Start the application on macOS/Linux:

```bash
./mvnw spring-boot:run
```

By default, the app uses:

```env
ASSISTANT_AI_PROVIDER=ollama
OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_MODEL=qwen3:4b
```

## Configure Claude

Set the provider and API key:

```env
ASSISTANT_AI_PROVIDER=anthropic
ANTHROPIC_API_KEY=your-key
CLAUDE_MODEL=claude-3-5-haiku-latest
```

Then start the application:

```bash
mvnw.cmd spring-boot:run
```

Do not commit real API keys. `.env` is ignored by Git; use `.env.example` as a safe template.

## Environment variables

| Variable | Default | Description |
| --- | --- | --- |
| `ASSISTANT_AI_PROVIDER` | `ollama` | Active provider: `ollama` or `anthropic`. |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | Ollama server URL. |
| `OLLAMA_MODEL` | `qwen3:4b` | Ollama chat model. |
| `ANTHROPIC_API_KEY` | empty | Claude API key. Required only when selecting Anthropic. |
| `CLAUDE_MODEL` | `claude-3-5-haiku-latest` | Claude model name. |

## API examples

Chat:

```bash
curl -X POST http://localhost:5002/api/assistant/chat \
  -H "Content-Type: application/json" \
  -d "{\"message\":\"Hello Mave\"}"
```

Windows PowerShell:

```powershell
Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:5002/api/assistant/chat" `
  -ContentType "application/json" `
  -Body '{"message":"Hello Mave"}'
```

Example response:

```json
{
  "response": "Hello. I am Mave...",
  "provider": "ollama",
  "model": "qwen3:4b",
  "conversationId": "generated-uuid",
  "timestamp": "2026-08-02T22:00:00Z"
}
```

Continue a conversation by reusing the returned `conversationId`:

```json
{
  "message": "What did I just ask?",
  "conversationId": "generated-uuid"
}
```

Provider information:

```bash
curl http://localhost:5002/api/assistant/providers
```

Example response:

```json
{
  "selectedProvider": "ollama",
  "providers": [
    {
      "name": "ollama",
      "model": "qwen3:4b",
      "selected": true,
      "available": true
    },
    {
      "name": "anthropic",
      "model": "claude-3-5-haiku-latest",
      "selected": false,
      "available": false
    }
  ]
}
```

Assistant health:

```bash
curl http://localhost:5002/api/assistant/health
```

Spring Boot Actuator health:

```bash
curl http://localhost:5002/actuator/health
```

## Run tests

Windows:

```bash
mvnw.cmd test
```

macOS/Linux:

```bash
./mvnw test
```

## Phase 2B: Local text-to-speech with Piper

Phase 2B adds local text-to-speech generation to Mave. The Spring Boot application still runs on `http://localhost:5002`; Piper runs as a separate local HTTP service, recommended on `http://127.0.0.1:8082`.

Flow:

```text
Text request
  -> Mave Spring Boot API on port 5002
  -> text, voice, and speed validation
  -> local Piper HTTP server on port 8082
  -> WAV audio
  -> audio/wav response from Mave
```

Phase 2A handles speech-to-text transcription through Whisper. Phase 2B handles the reverse direction only: text in, WAV audio out. It does not add wake-word detection, browser microphone capture, streaming audio, a frontend, or a combined voice-assistant pipeline.

### Verified Piper source and license

Use `OHF-Voice/piper1-gpl` through the official `piper-tts` Python package. Verified upstream details as of 2026-08-03:

- Repository: <https://github.com/OHF-Voice/piper1-gpl>
- Python package: <https://pypi.org/project/piper-tts/>
- Current PyPI version observed: `1.5.0`
- License: `GPL-3.0-or-later`
- Python requirement: Python `>=3.9`
- HTTP extra: `piper-tts[http]`
- HTTP server module: `python -m piper.http_server`
- Synthesis route: `POST /synthesize`
- Health/info route used by Mave: `GET /info`
- Voices route: `GET /voices`
- Voice repository: <https://huggingface.co/rhasspy/piper-voices>
- Voice repository license shown by Hugging Face: MIT; review each voice `MODEL_CARD` before commercial redistribution.

This project does not commit Piper binaries, Python packages, voice models, voice metadata, or generated speech.

### Recommended Windows directory layout

```text
C:\AI\piper\
  voices\
    en_US-lessac-medium.onnx
    en_US-lessac-medium.onnx.json
    optional-additional-voices
  output\
```

### Install Piper on Windows

Create and activate a virtual environment outside the repo:

```powershell
New-Item -ItemType Directory -Force C:\AI\piper | Out-Null
python -m venv C:\AI\piper\.venv
C:\AI\piper\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
python -m pip install "piper-tts[http]==1.5.0"
```

If your execution policy blocks virtual-environment activation, run the Python executable directly:

```powershell
C:\AI\piper\.venv\Scripts\python.exe -m pip install "piper-tts[http]==1.5.0"
```

### Download voices

Piper voices require both files:

- `<voice>.onnx`
- `<voice>.onnx.json`

English starter voice:

- Voice id: `en_US-lessac-medium`
- Language: English, United States (`en_US`)
- Quality: `medium`
- Model: <https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/en/en_US/lessac/medium/en_US-lessac-medium.onnx>
- Metadata: <https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/en/en_US/lessac/medium/en_US-lessac-medium.onnx.json>

Arabic voice availability:

- Voice id: `ar_JO-kareem-medium`
- Language: Arabic, Jordan (`ar_JO`)
- Quality: `medium`
- Model: <https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx>
- Metadata: <https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx.json>

Arabic TTS is supported by the architecture only when a compatible Arabic Piper voice is installed, configured, loaded, and manually verified. Do not treat Arabic speech as verified until that manual test is completed.

Optional helper for verified voice assets:

```powershell
.\scripts\download-piper-assets.ps1 -DestinationDirectory "C:\AI\piper\voices" -Voice en_US-lessac-medium
```

For Arabic assets:

```powershell
.\scripts\download-piper-assets.ps1 -DestinationDirectory "C:\AI\piper\voices" -Voice ar_JO-kareem-medium
```

The helper downloads only from the official `rhasspy/piper-voices` Hugging Face repository, refuses to overwrite existing files, and validates the documented MD5 checksums.

### Start Piper

Start the local Piper HTTP server on `127.0.0.1:8082`:

```powershell
.\scripts\start-piper.ps1 `
  -PythonCommand "C:\AI\piper\.venv\Scripts\python.exe" `
  -DataDirectory "C:\AI\piper\voices" `
  -Voice "en_US-lessac-medium" `
  -HostAddress "127.0.0.1" `
  -Port 8082
```

Equivalent underlying command:

```powershell
C:\AI\piper\.venv\Scripts\python.exe -m piper.http_server -m en_US-lessac-medium --data-dir C:\AI\piper\voices --host 127.0.0.1 --port 8082
```

Piper URLs:

- Info/health: `http://127.0.0.1:8082/info`
- Voices: `http://127.0.0.1:8082/voices`
- Synthesis: `http://127.0.0.1:8082/synthesize`

Stop Piper with `Ctrl+C` in the PowerShell window running the server.

### Check Piper setup

Read-only setup check:

```powershell
.\scripts\check-piper-setup.ps1 `
  -PythonCommand "C:\AI\piper\.venv\Scripts\python.exe" `
  -DataDirectory "C:\AI\piper\voices" `
  -Voice "en_US-lessac-medium" `
  -BaseUrl "http://127.0.0.1:8082" `
  -Port 8082
```

Add a temporary synthesis check:

```powershell
.\scripts\check-piper-setup.ps1 `
  -PythonCommand "C:\AI\piper\.venv\Scripts\python.exe" `
  -DataDirectory "C:\AI\piper\voices" `
  -Voice "en_US-lessac-medium" `
  -BaseUrl "http://127.0.0.1:8082" `
  -Port 8082 `
  -RunSynthesisCheck
```

The temporary WAV is created in the OS temp directory and deleted by the script.

### TTS configuration

`.env.example` contains safe defaults:

```env
SERVER_PORT=5002
ASSISTANT_NAME=Mave

PIPER_BASE_URL=http://127.0.0.1:8082
PIPER_SYNTHESIS_PATH=/synthesize
PIPER_HEALTH_PATH=/info
PIPER_VOICES_PATH=/voices
PIPER_DEFAULT_VOICE=en_US-lessac-medium
PIPER_ALLOWED_VOICES=en_US-lessac-medium
PIPER_OUTPUT_FORMAT=wav
PIPER_DEFAULT_SPEED=1.0
PIPER_MIN_SPEED=0.5
PIPER_MAX_SPEED=2.0
PIPER_CONNECT_TIMEOUT=5s
PIPER_REQUEST_TIMEOUT=60s
PIPER_MAX_TEXT_LENGTH=5000
```

Voice selection behavior:

- If `voice` is omitted, Mave uses `PIPER_DEFAULT_VOICE` when configured.
- If `voice` is provided, it must be listed in `PIPER_ALLOWED_VOICES` or equal the default voice.
- Mave never accepts voice model paths or Piper URLs from API clients.
- If Piper is started with one voice only, switching voices requires restarting Piper with another `-m` value or configuring Piper with voices available in its data directory.

Speed behavior:

- Mave accepts `speed` from `0.5` to `2.0`.
- Piper uses `length_scale`, where lower is faster and higher is slower.
- Mave maps `speed` to `length_scale = 1 / speed`.

### Mave TTS API

Speak:

```http
POST /api/assistant/speak
Content-Type: application/json
Accept: audio/wav
```

Response:

```http
HTTP/1.1 200 OK
Content-Type: audio/wav
Content-Disposition: inline; filename="mave-speech.wav"
X-Mave-TTS-Provider: piper
X-Mave-Voice: en_US-lessac-medium
X-Mave-Processing-Time-Ms: measured-value
```

Request:

```json
{
  "text": "Hello. I am Mave.",
  "voice": null,
  "speed": 1.0
}
```

Speech health:

```bash
curl http://localhost:5002/api/assistant/speech/health
```

Voices:

```bash
curl http://localhost:5002/api/assistant/speech/voices
```

curl:

```bash
curl -X POST "http://localhost:5002/api/assistant/speak" \
  -H "Content-Type: application/json" \
  -H "Accept: audio/wav" \
  --output mave-response.wav \
  -d '{
    "text": "Hello. I am Mave.",
    "speed": 1.0
  }'
```

Windows PowerShell with `curl.exe`:

```powershell
curl.exe -X POST "http://localhost:5002/api/assistant/speak" `
  -H "Content-Type: application/json" `
  -H "Accept: audio/wav" `
  --output "mave-response.wav" `
  -d "{`"text`":`"Hello. I am Mave.`",`"speed`":1.0}"
```

Windows PowerShell with `Invoke-WebRequest`:

```powershell
$body = @{
    text = "Hello. I am Mave."
    speed = 1.0
} | ConvertTo-Json

Invoke-WebRequest `
    -Method Post `
    -Uri "http://localhost:5002/api/assistant/speak" `
    -ContentType "application/json" `
    -Headers @{ Accept = "audio/wav" } `
    -Body $body `
    -OutFile ".\mave-response.wav"
```

Play the returned WAV with any local audio player, or double-click `mave-response.wav` in Windows Explorer.

### Validation and error behavior

Mave validates before calling Piper:

- Request body is required.
- `text` is required.
- `text` must not be blank after trimming.
- `text` must not exceed `PIPER_MAX_TEXT_LENGTH`.
- `voice` must be configured when supplied.
- `speed` must be finite and between `PIPER_MIN_SPEED` and `PIPER_MAX_SPEED`.
- Unknown JSON fields are rejected.
- Returned audio must have a WAV content type and a valid `RIFF`/`WAVE` signature.

Error mappings:

- `400`: invalid request, blank text, oversized text, unsupported voice, invalid speed
- `503`: Piper is offline or unreachable
- `504`: Piper request timed out
- `502`: Piper returned an upstream failure, malformed audio, empty audio, or an unexpected content type
- `500`: unexpected internal application failure

### Common Piper troubleshooting

- Missing model: confirm `<voice>.onnx` exists in `C:\AI\piper\voices`.
- Missing metadata: confirm `<voice>.onnx.json` exists next to the model.
- Port conflict: use `.\scripts\check-piper-setup.ps1` and stop the process using port `8082`, or configure a different `PIPER_BASE_URL`.
- Timeout: increase `PIPER_REQUEST_TIMEOUT`, reduce text length, or test Piper directly with `/synthesize`.
- Piper offline: start Piper before calling `/api/assistant/speak`; Mave still starts and chat/transcription remain available while Piper is offline.

### Files that must not be committed

- `.env`
- `/tools/piper/`
- `/voices/`
- `/generated-audio/`
- `*.onnx`
- `*.onnx.json`
- generated WAV files
- Piper binaries or downloaded Python package artifacts

### Automated verification

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
```

Standard tests use a mocked Piper HTTP server and do not require Piper, voice files, internet access, a microphone, a speaker, Ollama, Claude, Whisper, or a GPU.

Manual verification requires a real local Piper server:

1. Install Piper and download a voice.
2. Start Piper on `127.0.0.1:8082`.
3. Verify `http://127.0.0.1:8082/info`.
4. Verify `http://127.0.0.1:8082/synthesize` returns WAV.
5. Start Mave on `http://localhost:5002`.
6. Call `/api/assistant/speech/health`.
7. Call `/api/assistant/speak` and play the WAV.
8. Verify blank text, oversized text, unsupported voice, Piper-offline, timeout, and malformed-upstream cases.
9. Re-run existing chat and transcription checks.

### Phase 2B branch workflow

Start:

```powershell
git switch main
git pull --ff-only origin main
git switch -c phase/2b-local-text-to-speech
```

Work and verify:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
git status
git diff
```

Commit:

```powershell
git add .
git commit -m "Add Phase 2B local Piper text-to-speech"
```

Push:

```powershell
git push -u origin phase/2b-local-text-to-speech
```

Pull request title:

```text
Phase 2B: Add local Piper text-to-speech
```


## Phase 2A: Local speech-to-text transcription

Phase 2A adds local audio transcription to Mave without using a paid transcription service.

Flow:

```text
Audio file
  -> Mave Spring Boot API on http://localhost:5002
  -> audio validation
  -> local whisper.cpp HTTP server on http://127.0.0.1:8081
  -> normalized JSON transcription response
```

Implemented endpoints:

- `POST /api/assistant/transcribe`
- `GET /api/assistant/transcription/health`

Mave still starts when Whisper is offline. Offline Whisper is reported through the transcription health endpoint and through clear `503` errors during transcription.

### Windows prerequisites

- Java 21 or newer available to Maven.
- Maven wrapper from this repository.
- `git`.
- NVIDIA driver for GPU acceleration. This machine was checked with `nvidia-smi` and reported `NVIDIA GeForce RTX 4060`.
- Local `whisper.cpp` server installed outside the Git repository.

The recommended external folder layout is:

```text
C:\AI\whisper.cpp\
├── bin\
│   ├── whisper-server.exe
│   ├── whisper-cli.exe
│   └── required runtime DLL files
├── models\
│   ├── ggml-base.bin
│   └── ggml-small.bin
└── samples\
    └── sample.wav
```

Do not commit binaries, models, or recordings.

### Official whisper.cpp build

Use the official `ggml-org/whisper.cpp` project only:

```text
https://github.com/ggml-org/whisper.cpp
```

Verified release for this phase:

```text
v1.9.1
```

Official Windows release assets include:

- `whisper-bin-x64.zip` for CPU.
- `whisper-cublas-12.4.0-bin-x64.zip` for NVIDIA CUDA/cuBLAS.
- `whisper-cublas-11.8.0-bin-x64.zip` for older CUDA runtime compatibility.

For the RTX 4060, start with `whisper-cublas-12.4.0-bin-x64.zip` if the required NVIDIA runtime DLLs are present. If CUDA DLL errors occur, use the CPU archive or build from source using the official instructions.

Confirm server options after extraction:

```powershell
C:\AI\whisper.cpp\bin\whisper-server.exe --help
```

The verified server options used by `scripts/start-whisper.ps1` are:

- `--host`
- `--port`
- `--model`
- `--no-gpu` for CPU fallback

Verified HTTP routes:

- `GET /health`
- `POST /inference`

The verified multipart fields sent by Mave are:

- `file`
- `language`
- `response_format=verbose_json`
- `temperature=0.0`

### Models

Use a multilingual model because Mave supports Arabic and English.

Initial development model:

```text
ggml-base.bin
```

Optional better-quality model:

```text
ggml-small.bin
```

Do not use:

```text
ggml-base.en.bin
```

The `.en` model is English-only.

Download models only through the official `whisper.cpp` model instructions or official links referenced by that project. Spring Boot does not download models and does not hard-code model paths.

### Start Whisper

Use the provided script:

```powershell
.\scripts\start-whisper.ps1 `
  -WhisperDirectory "C:\AI\whisper.cpp\bin" `
  -ModelPath "C:\AI\whisper.cpp\models\ggml-base.bin" `
  -HostAddress "127.0.0.1" `
  -Port 8081
```

CPU fallback:

```powershell
.\scripts\start-whisper.ps1 `
  -WhisperDirectory "C:\AI\whisper.cpp\bin" `
  -ModelPath "C:\AI\whisper.cpp\models\ggml-base.bin" `
  -HostAddress "127.0.0.1" `
  -Port 8081 `
  -CpuOnly
```

Stop Whisper with `Ctrl+C` in the terminal running `whisper-server.exe`.

Check local setup:

```powershell
.\scripts\check-whisper-setup.ps1
```

This script checks NVIDIA visibility, expected Whisper executable/model paths, port `8081`, `/health`, and the root page. It makes no system-wide changes.

### Audio format support

Mave validates these configured extensions and lightweight file signatures:

- `wav`
- `mp3`
- `m4a`
- `flac`
- `ogg`
- `webm`

The guaranteed first integration format is:

```text
WAV, 16 kHz, mono, 16-bit PCM
```

Additional formats depend on the selected `whisper.cpp` build and whether the server was built or started with conversion support. Mave does not run FFmpeg automatically.

Optional manual FFmpeg conversion:

```powershell
ffmpeg -i input.m4a -ar 16000 -ac 1 -c:a pcm_s16le output.wav
```

### Environment variables

| Variable | Default | Description |
| --- | --- | --- |
| `SERVER_PORT` | `5002` | Spring Boot server port. |
| `ASSISTANT_NAME` | `Mave` | Assistant name in responses. |
| `WHISPER_BASE_URL` | `http://127.0.0.1:8081` | Local Whisper server base URL. |
| `WHISPER_TRANSCRIPTION_PATH` | `/inference` | Whisper transcription route. |
| `WHISPER_HEALTH_PATH` | `/health` | Whisper health route. |
| `WHISPER_DEFAULT_LANGUAGE` | `auto` | Default language when request omits `language`. |
| `WHISPER_CONNECT_TIMEOUT` | `5s` | Whisper connection timeout. |
| `WHISPER_REQUEST_TIMEOUT` | `120s` | Whisper transcription request timeout. |
| `WHISPER_MAX_FILE_SIZE` | `25MB` | Max uploaded audio file size. |
| `WHISPER_MAX_REQUEST_SIZE` | `26MB` | Max multipart request size. |

Existing Ollama and Claude variables remain unchanged.

### Transcribe through Mave

Start Mave:

```powershell
$env:SERVER_PORT="5002"
.\mvnw.cmd spring-boot:run
```

Health:

```powershell
curl.exe "http://localhost:5002/api/assistant/transcription/health"
```

Transcribe with `curl.exe`:

```powershell
curl.exe -X POST "http://localhost:5002/api/assistant/transcribe" `
  -H "Accept: application/json" `
  -F "audio=@sample.wav" `
  -F "language=auto"
```

Transcribe with `Invoke-RestMethod`:

```powershell
$response = Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:5002/api/assistant/transcribe" `
  -Form @{
      audio = Get-Item ".\sample.wav"
      language = "auto"
  }

$response
```

Successful response shape:

```json
{
  "transcript": "Hello Mave, can you hear me?",
  "detectedLanguage": "en",
  "requestedLanguage": "auto",
  "durationMs": 2435,
  "processingTimeMs": 1180,
  "provider": "whisper-cpp",
  "assistant": "Mave",
  "timestamp": "2026-08-02T20:45:00Z"
}
```

Only values returned by Whisper or measured by Mave are populated.

Supported language values:

- `auto`
- `en`
- `ar`

### Error behavior

- `400`: missing audio, empty file, unsupported extension/MIME type, invalid language, invalid audio signature.
- `413`: upload exceeds configured size limits.
- `503`: local Whisper server is offline or unreachable.
- `504`: Whisper request timed out.
- `502`: Whisper returned malformed or unexpected output.

Error responses use the existing Phase 1 API error shape.

### Common Whisper errors

- `whisper-server.exe was not found`: verify `C:\AI\whisper.cpp\bin`.
- `Whisper model was not found`: download `ggml-base.bin` or update `-ModelPath`.
- CUDA DLL errors: use the CPU archive, install the required NVIDIA runtime, or build from source with official CUDA instructions.
- Port conflict on `8081`: stop the process using that port or choose another Whisper port and set `WHISPER_BASE_URL`.
- Empty or bad transcription: test first with a short WAV: 16 kHz, mono, 16-bit PCM, 5-15 seconds.

### Automated tests

Normal tests use mocked Whisper HTTP servers. They do not require a real Whisper process, microphone, GPU, model file, Ollama, Claude, or internet after dependencies are resolved.

Windows:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
```

### Phase 2A limitations

This phase does not include text-to-speech, wake-word detection, continuous microphone listening, browser capture, WebSocket audio streaming, combined transcription-and-chat flow, database storage, authentication, tool calling, frontend UI, cloud transcription, automatic model downloads, or automatic Whisper process startup.

### Git phase workflow

Each future phase should use its own branch and be merged into `main` only after review and testing.

Suggested branch pattern:

```text
phase/<phase-number>-<short-feature-name>
```

Examples:

```text
phase/2a-local-transcription
phase/2b-local-text-to-speech
phase/2c-voice-orchestration
phase/3-push-to-talk-ui
phase/4-safe-assistant-tools
```

Start a phase:

```powershell
git switch main
git pull --ff-only origin main
git switch -c phase/2a-local-transcription
```

Work and verify:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
git status
git diff
```

Commit:

```powershell
git add .
git commit -m "Add Phase 2A local Whisper transcription"
```

Push:

```powershell
git push -u origin phase/2a-local-transcription
```

Review and merge through a GitHub pull request. Do not delete phase branches automatically.

Suggested PR title:

```text
Phase 2A: Add local Whisper speech-to-text transcription
```

## Phase 2C: Combined voice assistant orchestration

Phase 2C adds one combined voice pipeline for Mave while preserving the standalone Phase 1 chat, Phase 2A transcription, and Phase 2B speech endpoints.

Complete local flow:

```text
Uploaded audio
-> Mave Spring Boot API on http://localhost:5002
-> existing audio validation
-> existing whisper.cpp transcription service
-> existing AssistantService conversation chat
-> selected AI provider: Ollama or Anthropic Claude
-> existing Piper text-to-speech service
-> transcript + AI response + short-lived WAV URL
```

### Prerequisites and required phases

- Phase 1 text chat must be merged.
- Phase 2A local whisper.cpp transcription must be merged.
- Phase 2B local Piper text-to-speech must be merged.
- Mave runs on port `5002`.
- whisper.cpp must be started manually on the configured port, normally `http://127.0.0.1:8081`.
- Piper must be started manually on the configured port, normally `http://127.0.0.1:8082`.
- Ollama must be running when `ASSISTANT_AI_PROVIDER=ollama`.
- `ANTHROPIC_API_KEY` must be configured when `ASSISTANT_AI_PROVIDER=anthropic`.

Spring Boot does not start Whisper, Piper, Ollama, or Claude automatically.

### Configuration

New optional environment variables:

```env
VOICE_PIPELINE_ENABLED=true
VOICE_AUDIO_TTL=5m
VOICE_AUDIO_CLEANUP_INTERVAL=1m
VOICE_AUDIO_MAX_ITEMS=100
VOICE_AUDIO_MAX_TOTAL_BYTES=104857600
```

Existing variables such as `SERVER_PORT=5002`, `ASSISTANT_NAME=Mave`, `WHISPER_BASE_URL`, `PIPER_BASE_URL`, `ASSISTANT_AI_PROVIDER`, `OLLAMA_MODEL`, and `CLAUDE_MODEL` remain unchanged.

Generated audio is stored only in memory. It is not written permanently, and it is removed on expiration or application shutdown.

### Combined endpoint

```http
POST /api/assistant/voice
Content-Type: multipart/form-data
```

Full local URL:

```text
http://localhost:5002/api/assistant/voice
```

Multipart fields:

- `audio`: required file
- `language`: optional; uses the same transcription validation as Phase 2A, normally `auto`, `en`, or `ar`
- `conversationId`: optional; reuses the same conversation history as text chat
- `voice`: optional; accepted only when configured by the existing Piper voice validation
- `speed`: optional; accepted only within the configured Piper speed range

Successful responses include the assistant name, transcript, requested/detected language when available, AI response, provider/model metadata, conversation ID, generated-audio URL, timings, and timestamp.

The `audio.url` is relative:

```text
/api/assistant/audio/{audioId}
```

The WAV bytes are not Base64-embedded in JSON.

### Generated-audio endpoint

```http
GET /api/assistant/audio/{audioId}
```

Successful response:

```http
HTTP/1.1 200 OK
Content-Type: audio/wav
Content-Disposition: inline; filename="mave-response.wav"
Cache-Control: no-store
X-Mave-Voice: configured-or-server-default
X-Mave-Audio-Expires-At: <instant>
```

Audio IDs are opaque UUIDs. The endpoint treats IDs only as lookup keys and does not use them as file paths.

Generated audio may be fetched multiple times until it expires. Expired or unknown IDs return `404` using the normal JSON error schema.

### Pipeline health

```http
GET /api/assistant/voice/health
```

The health response reports the three required stages:

- transcription: existing Whisper health check
- ai: currently selected configured AI provider
- speech: existing Piper health check

`ready=true` only when the voice pipeline is enabled and all required stages are available. The health endpoint does not run transcription, chat generation, or speech synthesis.

### Windows startup order

Use the Phase 2A and Phase 2B scripts already in this repository:

```text
1. Start Ollama, if using Ollama.
2. Start whisper.cpp with scripts\start-whisper.ps1.
3. Start Piper with scripts\start-piper.ps1.
4. Start Mave Spring Boot on port 5002.
5. Check /api/assistant/voice/health.
6. Submit a voice request.
7. Retrieve and play the generated WAV.
```

Start Mave:

```powershell
.\mvnw.cmd spring-boot:run
```

If your shell still points to Java 8, set `JAVA_HOME` to a Java 21-compatible JDK first.

### curl.exe example

```powershell
curl.exe -X POST "http://localhost:5002/api/assistant/voice" `
  -H "Accept: application/json" `
  -F "audio=@sample.wav" `
  -F "language=auto"
```

With a conversation ID:

```powershell
curl.exe -X POST "http://localhost:5002/api/assistant/voice" `
  -H "Accept: application/json" `
  -F "audio=@follow-up.wav" `
  -F "language=en" `
  -F "conversationId=existing-conversation-id"
```

With configured Piper options:

```powershell
curl.exe -X POST "http://localhost:5002/api/assistant/voice" `
  -H "Accept: application/json" `
  -F "audio=@sample.wav" `
  -F "language=auto" `
  -F "voice=en_US-lessac-medium" `
  -F "speed=1.0"
```

### PowerShell example

```powershell
$response = Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:5002/api/assistant/voice" `
  -Form @{
      audio = Get-Item ".\first-question.wav"
      language = "auto"
  }

$response
```

Retrieve the generated audio:

```powershell
Invoke-WebRequest `
  -Uri "http://localhost:5002$($response.audio.url)" `
  -OutFile ".\mave-response.wav"
```

Play the WAV on Windows:

```powershell
Start-Process ".\mave-response.wav"
```

Follow up using the same conversation:

```powershell
$followUp = Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:5002/api/assistant/voice" `
  -Form @{
      audio = Get-Item ".\follow-up.wav"
      language = "auto"
      conversationId = $response.conversationId
  }

$followUp
```

Text chat and voice chat share the same in-memory conversation store. Use the returned `conversationId` across `/api/assistant/chat` and `/api/assistant/voice` to preserve memory.

### Manual checks

English voice test:

1. Start Ollama or configure Claude.
2. Start Whisper.
3. Start Piper with an English voice.
4. Start Mave.
5. POST an English WAV to `/api/assistant/voice`.
6. Confirm the transcript, AI response, provider metadata, conversation ID, and audio URL are returned.
7. Download and play the generated WAV.

Arabic transcription test:

1. Start Whisper with Arabic-capable model support.
2. POST Arabic audio with `language=auto` or `language=ar`.
3. Confirm transcription succeeds.
4. Test Arabic TTS only when a compatible Arabic Piper voice is installed and configured.

Failure checks:

- Stop Whisper: `/api/assistant/voice/health` should report transcription unavailable and voice requests should fail at stage `TRANSCRIPTION`.
- Stop Ollama or remove Claude credentials for the selected provider: voice requests should fail at stage `AI`.
- Stop Piper: voice requests should fail at stage `SYNTHESIS`.
- Submit silent or blank-recognition audio: voice requests should return `422` and should not call AI or Piper.
- Use an expired generated-audio URL: response should be `404`.

Timeouts are controlled by the existing Whisper, AI-provider, and Piper timeout settings. Timeout errors are mapped to the failing stage.

### Error-stage mapping

Voice pipeline errors include `stage` when applicable:

- `VALIDATION`: invalid voice request or disabled voice pipeline
- `TRANSCRIPTION`: Whisper unavailable, timeout, malformed transcription, blank transcript
- `AI`: selected provider unavailable, timeout, invalid or blank AI response
- `SYNTHESIS`: Piper unavailable, timeout, unsupported or malformed generated audio
- `AUDIO_STORAGE`: temporary generated-audio cache unavailable or full

Synthesis failure after text generation is treated as a failed voice request, not as HTTP `200` with missing audio.

### Security and storage limits

- Raw recordings are not permanently stored.
- Generated WAV bytes are stored only in bounded memory.
- Default TTL is 5 minutes.
- Default cleanup interval is 1 minute.
- Default maximum items is 100.
- Default maximum total generated-audio memory is 100 MB.
- Audio IDs are unpredictable UUIDs.
- `Cache-Control: no-store` is set on generated-audio responses.
- The API does not accept service URLs, model paths, voice paths, or output paths from requests.
- No wake word, continuous listening, browser microphone capture, WebSocket streaming, frontend, database persistence, cloud speech service, voice cloning, tool calling, or OS control is implemented in Phase 2C.

### Automated tests

Normal tests mock external services and do not require real Whisper, Ollama, Claude, Piper, a microphone, speakers, GPU, downloaded models, or downloaded voices.

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
```

Clearly distinguish these from real local end-to-end verification. Passing mocked tests does not prove the full local voice pipeline works with running Whisper, AI provider, and Piper services.

### Phase 2C branch workflow

Start:

```powershell
git switch main
git pull --ff-only origin main
git switch -c phase/2c-voice-orchestration
```

Verify:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
git status
git diff
```

Commit:

```powershell
git add .
git commit -m "Add Phase 2C combined voice orchestration"
```

Push:

```powershell
git push -u origin phase/2c-voice-orchestration
```

Suggested PR title:

```text
Phase 2C: Combine transcription, AI chat, and speech synthesis
```

Suggested PR checklist:

```text
- [ ] Phase 1 tests pass
- [ ] Phase 2A tests pass
- [ ] Phase 2B tests pass
- [ ] Phase 2C tests pass
- [ ] Mave runs on port 5002
- [ ] Whisper integration remains unchanged
- [ ] Ollama and Claude selection remain unchanged
- [ ] Piper integration remains unchanged
- [ ] Voice endpoint returns transcript and AI response
- [ ] Generated audio can be retrieved
- [ ] Generated audio expires automatically
- [ ] Conversation memory works across text and voice
- [ ] English end-to-end flow was manually tested
- [ ] Arabic transcription was manually tested
- [ ] Arabic TTS status is documented honestly
- [ ] Whisper-offline behavior was tested
- [ ] AI-provider-offline behavior was tested
- [ ] Piper-offline behavior was tested
- [ ] No audio files were committed
- [ ] No models or binaries were committed
- [ ] README was updated
- [ ] No secrets were committed
```



## Common errors

- `Provider unavailable` for Ollama: ensure `ollama serve` is running and `OLLAMA_BASE_URL` points to the running Ollama server.
- Ollama model not found: run `ollama pull qwen3:4b` or set `OLLAMA_MODEL` to a model already installed locally.
- Missing Claude credentials: set `ANTHROPIC_API_KEY` when `ASSISTANT_AI_PROVIDER=anthropic`.
- Unknown provider: set `ASSISTANT_AI_PROVIDER` to either `ollama` or `anthropic`.
- Long requests rejected: chat messages are limited to 10,000 characters.

## Phase 3: Tiny push-to-talk web interface

Phase 3 adds a compact browser interface for speaking to Mave without a separate frontend server. The page is served by Spring Boot static resources and is available at:

```text
http://localhost:5002/
```

The application port remains `5002`. The browser uses same-origin relative URLs for every API call.

### What the interface does

- Shows voice-pipeline readiness from `GET /api/assistant/voice/health`.
- Records microphone audio after a user presses the push-to-talk button.
- Uploads the captured file to `POST /api/assistant/voice` as multipart field `audio`.
- Reuses the returned `conversationId` for follow-up voice and text requests.
- Displays the recognized transcript and Mave’s text response using safe text rendering.
- Retrieves the returned generated-audio URL, plays the WAV response, and provides Replay and Stop buttons.
- Provides a text fallback through the existing `POST /api/assistant/chat` endpoint.
- Provides Cancel, Retry Health, and Clear Conversation controls.

### Required services and startup order

For the full voice flow, start the local dependencies first:

1. Start Ollama, or configure Claude with `ASSISTANT_AI_PROVIDER=anthropic` and `ANTHROPIC_API_KEY`.
2. Start whisper.cpp on the configured `WHISPER_BASE_URL` (default `http://127.0.0.1:8081`).
3. Start Piper on the configured `PIPER_BASE_URL` (default `http://127.0.0.1:8082`).
4. Start Mave:

```powershell
.\mvnw.cmd spring-boot:run
```

5. Open:

```text
http://localhost:5002/
```

### Browser requirements

Voice recording requires:

- a secure browser context (`localhost` is acceptable);
- `navigator.mediaDevices.getUserMedia`;
- `MediaRecorder`;
- at least one Mave-supported recording MIME type.

The UI checks `MediaRecorder.isTypeSupported(...)` at runtime. Preferred upload formats are:

```text
audio/webm;codecs=opus -> mave-recording.webm
audio/webm             -> mave-recording.webm
audio/ogg;codecs=opus  -> mave-recording.ogg
audio/ogg              -> mave-recording.ogg
audio/wav              -> mave-recording.wav
```

The Phase 2A transcription validator accepts `webm`, `ogg`, and `wav` when the file signature and MIME type match. The UI does not upload WebM bytes with a `.wav` filename.

Expected browser behavior:

- Current Chrome and Edge on Windows are expected to use WebM/Opus.
- Firefox is expected to use WebM or Ogg when supported.
- Safari support is limited because `MediaRecorder` audio MIME support varies; use the text fallback when recording is unavailable.

Only browsers actually tested during a release should be checked in the pull-request checklist.

### Microphone permission and push-to-talk behavior

Mave requests microphone permission only after the user presses the microphone button. It does not request microphone access on page load.

Pointer behavior:

- press and hold the microphone button to start recording;
- release to stop and submit;
- pointer cancellation stops safely without submitting.

Keyboard behavior:

- focus the microphone button;
- hold Space or Enter to record;
- release the key to stop and submit;
- repeated keydown events do not start duplicate recordings.

Recording limits:

- minimum recording duration: 300 ms;
- maximum recording duration: 60 seconds;
- the browser stops all microphone tracks after each recording.

### Request flow

Voice request:

```text
Browser recording
  -> POST /api/assistant/voice multipart/form-data
  -> transcript + response + conversationId + audio metadata
  -> GET /api/assistant/audio/{audioId}
  -> browser playback
```

Text fallback:

```text
Text input
  -> POST /api/assistant/chat
  -> response + conversationId
```

Text fallback does not synthesize speech in Phase 3. Use voice input when audio output is required.

### Conversation behavior

The browser keeps the active `conversationId` in JavaScript state and `sessionStorage`, so a refresh in the same browser session can continue the conversation. Clear Conversation:

- removes the browser-side conversation ID;
- clears visible transcript and response text;
- stops playback;
- revokes temporary browser object URLs;
- resets the UI.

The backend conversation store remains in application memory until the application restarts or until future backend conversation management is added.

### Generated audio behavior

The UI uses the generated-audio URL returned by `POST /api/assistant/voice`. Audio is short-lived and served by `GET /api/assistant/audio/{audioId}` with `Cache-Control: no-store`.

If the browser blocks autoplay, use Replay response. If generated audio expires, send a new voice request.

### Voice health indicator

The page checks `GET /api/assistant/voice/health` on load and when Retry is pressed. It displays:

- `Voice ready` when the full pipeline is available;
- `Voice unavailable` with the unavailable stage names when the health response identifies them;
- `Voice health unavailable` when the health endpoint cannot be reached.

The text fallback can still be useful when the full voice pipeline is unavailable, provided the selected AI provider is reachable.

### Error handling

The UI handles and displays user-safe messages for:

- microphone permission denied;
- no microphone detected;
- unsupported microphone recording APIs;
- insecure context;
- microphone already in use;
- empty or too-short recordings;
- oversized uploads;
- unsupported audio format;
- network failures;
- request cancellation;
- transcription, AI, and synthesis stage failures;
- generated-audio expiration;
- audio playback failures.

Server errors are parsed from the existing JSON error format. The UI uses `textContent` and does not render server or AI content as HTML.

### Privacy behavior

- Microphone access starts only after user interaction.
- Microphone tracks are stopped after each request.
- Browser recordings are sent to the local Mave backend.
- Whisper and Piper run locally when configured as documented.
- Ollama runs locally; Claude requests are cloud-based when Claude is selected.
- Audio recordings are not intentionally stored permanently by this UI.
- Generated audio is short-lived.
- Conversation history is currently held in application memory.
- Browser conversation state can reset when the session is cleared.

Do not claim full offline privacy when Claude is selected.

### Security and accessibility

The static interface uses:

- same-origin relative API URLs;
- no frontend secrets;
- no external CDNs;
- no inline event-handler attributes;
- safe generated-audio URL validation for `/api/assistant/audio/...`;
- `X-Content-Type-Options: nosniff`;
- `Referrer-Policy: no-referrer`;
- `Permissions-Policy: microphone=(self)`;
- a Content Security Policy allowing same-origin scripts/styles/API calls and same-origin/blob media.

Accessibility behavior:

- semantic HTML;
- a real push-to-talk `<button>`;
- visible focus styles;
- `aria-pressed` while recording;
- `aria-live` status updates;
- `role="alert"` for errors;
- clear labels for Replay, Stop, Retry, Cancel, and Clear;
- responsive touch targets;
- reduced-motion support.

### Manual browser test checklist

Run these checks with real local services before marking the PR ready:

1. Ollama or Claude is available.
2. Whisper is running.
3. Piper is running.
4. Mave starts on port `5002`.
5. The page loads at `http://localhost:5002/`.
6. Voice-pipeline status is shown.
7. Microphone permission is requested only after interaction.
8. Permission approval works.
9. Permission denial produces a clear error.
10. Holding the button starts recording.
11. Releasing the button stops and submits.
12. Recording timer works.
13. Audio reaches `POST /api/assistant/voice`.
14. Transcript appears.
15. Mave’s response appears.
16. Generated audio plays.
17. Replay works.
18. Stop playback works.
19. Follow-up request reuses the conversation ID.
20. Text fallback works.
21. Text and voice share conversation memory.
22. Clear Conversation starts a new browser conversation.
23. Silent audio produces a useful message.
24. Very short recording is handled.
25. Maximum recording limit works.
26. Whisper-offline behavior is understandable.
27. AI-provider-offline behavior is understandable.
28. Piper-offline behavior is understandable.
29. Generated-audio expiration is handled.
30. Request cancellation works.
31. Duplicate submissions are prevented.
32. Microphone tracks stop after recording.
33. No audio recording is saved permanently.
34. Keyboard interaction works.
35. Mobile-width layout works.
36. Reduced-motion mode works.
37. Browser console has no unexpected errors.
38. All Maven tests pass with Java 21.

Record which browsers were actually tested. At minimum, test Chrome or Edge on Windows and one additional available browser when practical.

### Common browser errors

- `Microphone permission was denied`: allow microphone access in browser site settings.
- `No microphone was detected`: connect or enable a microphone and retry.
- `Microphone capture requires localhost or HTTPS`: use `http://localhost:5002/` locally or HTTPS outside local development.
- `This browser does not support microphone recording`: use the text fallback or a browser with `MediaRecorder`.
- `Unsupported audio MIME type`: the browser selected a format the backend does not accept; try Chrome or Edge.
- `Browser autoplay was blocked`: press Replay response.
- `Generated audio is missing or expired`: submit a new request.

### Automated tests

Run:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
```

The Phase 3 static-resource tests verify:

- `GET /` returns the interface;
- the HTML content type is correct;
- `/js/mave.js` is available;
- `/css/mave.css` is available;
- private files such as `.env` and `application.yaml` are not served as static resources;
- API routes are not shadowed by the static page;
- browser security headers are present.

These tests do not require a real microphone, Whisper, Ollama, Claude, Piper, GPU, or internet access after Maven dependencies are available locally.

### Phase 3 branch workflow

Start:

```powershell
git switch main
git pull --ff-only origin main
git switch -c phase/3-push-to-talk-ui
```

Verify:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
git status
git diff
```

Commit:

```powershell
git add .
git commit -m "Add Phase 3 push-to-talk web interface"
```

Push:

```powershell
git push -u origin phase/3-push-to-talk-ui
```

Suggested PR title:

```text
Phase 3: Add Mave push-to-talk web interface
```

Suggested PR checklist:

```text
- [ ] Phase 1 tests pass
- [ ] Phase 2A tests pass
- [ ] Phase 2B tests pass
- [ ] Phase 2C tests pass
- [ ] Phase 3 tests pass
- [ ] Mave runs on port 5002
- [ ] Interface loads from Spring Boot
- [ ] Microphone permission is user initiated
- [ ] Push-to-talk recording works
- [ ] Recorded format is accepted by the backend
- [ ] Transcript is displayed
- [ ] AI response is displayed
- [ ] Generated audio plays
- [ ] Replay and Stop controls work
- [ ] Conversation memory works across voice requests
- [ ] Text fallback works
- [ ] Clear conversation works
- [ ] Permission denial was tested
- [ ] Dependency-offline states were tested
- [ ] Keyboard accessibility was tested
- [ ] Mobile layout was checked
- [ ] No recordings were committed
- [ ] No generated audio was committed
- [ ] No secrets were exposed in JavaScript
- [ ] README was updated
```

Do not merge this branch automatically.

### Phase 3 limitations and next recommendation

Phase 3 intentionally does not include wake-word detection, continuous listening, WebSocket streaming, partial transcripts, streaming tokens, barge-in, authentication, user accounts, custom voice training, or a frontend framework.

Recommended next phase: add focused browser automation or lightweight JavaScript unit tests once a frontend test strategy is selected, then consider optional response speech for text fallback if it can reuse the existing speech endpoint cleanly.

## Phase 4: Safe assistant tools

Phase 4 adds a deny-by-default tool-calling layer for Mave. The tool system is deliberately small: read-only tools may run automatically, while any computer action creates a short-lived pending action that must be explicitly confirmed in the browser UI before execution.

Mave cannot execute arbitrary commands. It cannot run PowerShell, `cmd.exe`, shell snippets, AI-generated executables, AI-generated arguments, arbitrary file paths, browser automation, package managers, service management, registry edits, deletion, clipboard access, screenshots, webcam access, email, calendar changes, purchases, or financial actions.

### Safe tool architecture

The backend separates:

- `AssistantToolDefinition`: trusted metadata, risk classification, and confirmation policy.
- `AssistantToolRegistry`: central registration and safe metadata listing.
- read-only Java tools: execute immediately after typed input validation.
- `ConfirmableAssistantAction`: creates pending actions instead of executing side effects.
- `PendingActionStore`: bounded, thread-safe, in-memory confirmation state.
- `ToolAuditStore`: bounded, in-memory audit events for diagnostics and tests.
- `ApprovedApplicationLauncher`: production `ProcessBuilder(List<String>)` launcher using only trusted configuration.

Spring AI integration uses Spring AI 2.0.0 `ToolCallingChatOptions`, `ToolCallback`, and `ToolCallingManager`. Public tool IDs use names such as `datetime.current`; Spring AI function names use provider-safe names such as `datetime_current`.

### Registered tools

| Tool ID | Function name | Risk | Confirmation |
| --- | --- | --- | --- |
| `datetime.current` | `datetime_current` | `READ_ONLY` | No |
| `system.summary` | `system_summary` | `READ_ONLY` | No |
| `mave.status` | `mave_status` | `READ_ONLY` | No |
| `applications.list-approved` | `applications_list_approved` | `READ_ONLY` | No |
| `applications.request-open` | `applications_request_open` | `LOW_RISK_ACTION` | Yes |

Read-only tools return bounded JSON results. The system-summary tool excludes usernames, home directories, environment variables, IP/MAC addresses, process lists, command-line arguments, tokens, API keys, hostnames, full filesystem paths, installed software lists, and browser history.

### Approved application actions

Initial allowlist:

- `calculator` → Calculator
- `notepad` → Notepad

Only configured application IDs are accepted. API clients and AI models cannot supply executable paths, command strings, shell arguments, working directories, environment variables, URLs, or file paths. Commands are never exposed through public API responses.

Application launching uses:

```java
new ProcessBuilder(configuredCommandList).start();
```

It never invokes `cmd.exe`, PowerShell, or a shell wrapper.

### Confirmation flow

When the model calls `applications.request-open`, the backend creates one pending action for the response and returns metadata:

```json
{
  "pendingAction": {
    "id": "secure-random-id",
    "toolId": "applications.request-open",
    "title": "Open Calculator",
    "summary": "Open Calculator on this computer.",
    "expiresAt": "2026-08-03T15:02:00Z",
    "status": "PENDING"
  }
}
```

The browser renders a confirmation card with Confirm and Cancel buttons. Buttons are disabled after one choice. The action is not executed until `POST /api/assistant/actions/{actionId}/confirm` succeeds. Rejection uses `POST /api/assistant/actions/{actionId}/reject`.

Pending actions expire after the configured TTL and are not persisted across application restarts. Expired pending actions return `410 Gone`. Unknown pending actions return `404`.

### Endpoints

```http
GET /api/assistant/tools
GET /api/assistant/tools/health
GET /api/assistant/actions/{actionId}
POST /api/assistant/actions/{actionId}/confirm
POST /api/assistant/actions/{actionId}/reject
```

Tool metadata and health endpoints do not expose executable commands or raw configuration.

### Text and voice behavior

Text chat and the combined voice endpoint both support tool calls. Existing clients remain compatible because `pendingAction` is optional.

For read-only tool requests, Mave sends tool results back to the selected AI provider and returns the final model answer. For action requests, Mave returns a confirmation message and structured pending-action metadata. Voice responses synthesize the confirmation message using the existing Piper path.

Confirmation result speech is not automatically generated in this phase; the browser displays the real execution result returned by the backend.

### Configuration

Environment variables:

```env
MAVE_TOOLS_ENABLED=true
MAVE_SYSTEM_SUMMARY_TOOL_ENABLED=true
MAVE_APPLICATION_TOOLS_ENABLED=true
MAVE_DEFAULT_TIME_ZONE=Asia/Amman
MAVE_PENDING_ACTION_TTL=2m
MAVE_PENDING_ACTION_CLEANUP_INTERVAL=30s
MAVE_MAX_PENDING_ACTIONS=50
MAVE_TOOL_AUDIT_MAX_EVENTS=500
MAVE_MAX_TOOL_RESULT_CHARACTERS=10000
MAVE_MAX_READ_ONLY_TOOL_CALLS_PER_REQUEST=3
MAVE_MAX_ACTION_PROPOSALS_PER_REQUEST=1
```

Disable all tools:

```env
MAVE_TOOLS_ENABLED=false
```

Disable application actions only:

```env
MAVE_APPLICATION_TOOLS_ENABLED=false
```

Approved applications are configured under `assistant.tools.applications.allowed` in `application.yaml`. Do not commit machine-specific private executable paths.

### Ollama and Claude compatibility

Tool calling depends on the selected provider/model supporting function/tool calls. Normal chat remains available when tool calling is unsupported or unreliable. The application does not parse natural-language model output into commands as a fallback.

Manual test status should be documented per PR:

- Ollama model name and version tested.
- Successful and unreliable tool patterns.
- Claude status, only when a real API key was used.

### Automated tests

Run:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
```

Phase 4 tests cover safe tool metadata, date/time validation, approved application metadata safety, pending-action expiration and concurrency, confirmation/rejection endpoints, and compatibility with existing chat/voice tests. Automated tests do not launch real Windows applications.

### Manual checklist

- [ ] UI loads at `http://localhost:5002/`
- [ ] Normal text chat still works
- [ ] Push-to-talk still works
- [ ] “What time is it?” uses `datetime.current`
- [ ] “What system are you running on?” uses `system.summary`
- [ ] “What Mave services are running?” uses `mave.status`
- [ ] “Which applications can you open?” lists only approved applications
- [ ] “Open Calculator” creates a confirmation card
- [ ] Calculator does not open before confirmation
- [ ] Confirm opens Calculator once
- [ ] Cancel prevents execution
- [ ] Double-click Confirm does not launch twice
- [ ] Expired confirmations cannot execute
- [ ] Voice requests can create confirmation cards
- [ ] Normal conversation continues afterward
- [ ] Tools-disabled mode keeps chat working

### Phase 4 branch workflow

Start:

```powershell
git switch main
git pull --ff-only origin main
git switch -c phase/4-safe-assistant-tools
```

Verify:

```powershell
.\mvnw.cmd test
.\mvnw.cmd clean verify
git status
git diff
```

Commit:

```powershell
git add .
git commit -m "Add Phase 4 safe assistant tools"
```

Push:

```powershell
git push -u origin phase/4-safe-assistant-tools
```

Suggested PR title:

```text
Phase 4: Add safe assistant tools and confirmation flow
```

Suggested PR checklist:

```text
- [ ] All previous phase tests pass
- [ ] Phase 4 tests pass
- [ ] Mave runs on port 5002
- [ ] Date-time tool works
- [ ] Safe system-summary tool works
- [ ] Mave-status tool works
- [ ] Approved-app list works
- [ ] Application launch requires confirmation
- [ ] Application does not open before confirmation
- [ ] Confirm launches an approved app once
- [ ] Reject prevents execution
- [ ] Expired actions cannot execute
- [ ] Duplicate confirmation cannot execute twice
- [ ] Unknown app IDs are rejected
- [ ] No arbitrary commands are accepted
- [ ] No executable paths are exposed
- [ ] Text tool flow was manually tested
- [ ] Voice tool flow was manually tested
- [ ] Browser confirmation UI was manually tested
- [ ] Ollama tool calling was manually tested
- [ ] Claude testing status is documented
- [ ] No secrets or machine-private paths were committed
- [ ] README was updated
```

Do not merge this branch automatically.

### Known limitations

Tool history is in memory only. Pending actions are lost on restart. Only one pending action is created per assistant response. The browser does not accept voice phrases as confirmation; confirmation must be an explicit button action. Provider/model tool-call reliability must be verified manually for the configured Ollama model and optional Claude key.
