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

Pull request checklist:

```text
- [ ] Existing Phase 1 tests pass
- [ ] Existing Phase 2A tests pass
- [ ] New Phase 2B tests pass
- [ ] Mave runs on port 5002
- [ ] Piper configuration is externalized
- [ ] English speech was manually tested
- [ ] Arabic speech was tested or documented as unavailable
- [ ] Piper-offline behavior returns HTTP 503
- [ ] Timeout behavior was tested
- [ ] WAV response was validated
- [ ] No Piper binaries were committed
- [ ] No voice models were committed
- [ ] No generated speech was committed
- [ ] README was updated
- [ ] No secrets were committed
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

Suggested PR checklist:

```text
- [ ] Existing Phase 1 tests pass
- [ ] New Phase 2A tests pass
- [ ] Application starts on port 5002
- [ ] Whisper integration is configurable
- [ ] English transcription was tested
- [ ] Arabic transcription was tested
- [ ] Whisper-offline behavior was tested
- [ ] No binaries or models were committed
- [ ] README was updated
- [ ] No secrets were committed
```

## Common errors

- `Provider unavailable` for Ollama: ensure `ollama serve` is running and `OLLAMA_BASE_URL` points to the running Ollama server.
- Ollama model not found: run `ollama pull qwen3:4b` or set `OLLAMA_MODEL` to a model already installed locally.
- Missing Claude credentials: set `ANTHROPIC_API_KEY` when `ASSISTANT_AI_PROVIDER=anthropic`.
- Unknown provider: set `ASSISTANT_AI_PROVIDER` to either `ollama` or `anthropic`.
- Long requests rejected: chat messages are limited to 10,000 characters.
