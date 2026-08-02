# Configuration

Main configuration file:

```text
src/main/resources/application.yaml
```

## Current defaults

```yaml
server:
  port: 5002

assistant:
  name: Mave
  ai:
    provider: ${ASSISTANT_AI_PROVIDER:ollama}
    request-timeout: 60s
  conversation:
    max-history-messages: 20

spring:
  ai:
    model:
      chat: ${ASSISTANT_AI_PROVIDER:ollama}
    ollama:
      base-url: ${OLLAMA_BASE_URL:http://localhost:11434}
      chat:
        model: ${OLLAMA_MODEL:qwen3:4b}
        temperature: 0.7
    anthropic:
      api-key: ${ANTHROPIC_API_KEY:}
      chat:
        model: ${CLAUDE_MODEL:claude-3-5-haiku-latest}
        temperature: 0.7
        max-tokens: 2048
```

## Environment variables

| Variable | Default | Required | Description |
| --- | --- | --- | --- |
| `ASSISTANT_AI_PROVIDER` | `ollama` | No | Active provider. Supported values: `ollama`, `anthropic`. |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | No | Ollama server URL. |
| `OLLAMA_MODEL` | `qwen3:4b` | No | Ollama model name. |
| `ANTHROPIC_API_KEY` | empty | Only for Anthropic | Claude API key. |
| `CLAUDE_MODEL` | `claude-3-5-haiku-latest` | No | Claude model name. |

## Safe `.env` template

Use `.env.example` as a template:

```env
ASSISTANT_AI_PROVIDER=ollama

OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_MODEL=qwen3:4b

ANTHROPIC_API_KEY=
CLAUDE_MODEL=
```

Do not commit `.env`. It is ignored by Git.

## Ollama configuration

Default:

```powershell
$env:ASSISTANT_AI_PROVIDER="ollama"
$env:OLLAMA_BASE_URL="http://localhost:11434"
$env:OLLAMA_MODEL="qwen3:4b"
```

Requirements:

```powershell
ollama serve
ollama pull qwen3:4b
```

## Anthropic configuration

```powershell
$env:ASSISTANT_AI_PROVIDER="anthropic"
$env:ANTHROPIC_API_KEY="your-real-api-key"
$env:CLAUDE_MODEL="claude-3-5-haiku-latest"
```

If `ASSISTANT_AI_PROVIDER=anthropic` and `ANTHROPIC_API_KEY` is empty, chat requests return a provider-unavailable error.

## Request timeout

The AI call timeout is controlled by:

```yaml
assistant:
  ai:
    request-timeout: 60s
```

This prevents chat requests from waiting forever when a provider is slow or unreachable.

## Conversation history limit

The maximum number of recent messages passed to the model is controlled by:

```yaml
assistant:
  conversation:
    max-history-messages: 20
```

The store is in-memory. Conversations are lost when the application restarts.
