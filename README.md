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

## Common errors

- `Provider unavailable` for Ollama: ensure `ollama serve` is running and `OLLAMA_BASE_URL` points to the running Ollama server.
- Ollama model not found: run `ollama pull qwen3:4b` or set `OLLAMA_MODEL` to a model already installed locally.
- Missing Claude credentials: set `ANTHROPIC_API_KEY` when `ASSISTANT_AI_PROVIDER=anthropic`.
- Unknown provider: set `ASSISTANT_AI_PROVIDER` to either `ollama` or `anthropic`.
- Long requests rejected: chat messages are limited to 10,000 characters.
