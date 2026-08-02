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
