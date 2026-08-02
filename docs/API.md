# API Reference

Base URL for local development:

```text
http://localhost:5002
```

Base path:

```text
/api/assistant
```

## Chat

```http
POST /api/assistant/chat
Content-Type: application/json
```

Request:

```json
{
  "message": "Hello Mave",
  "conversationId": null
}
```

Fields:

| Field | Required | Description |
| --- | --- | --- |
| `message` | Yes | User message. Must not be blank. Maximum length is 10,000 characters. |
| `conversationId` | No | Existing conversation ID. If absent, the server generates a UUID. |

Example using PowerShell:

```powershell
Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:5002/api/assistant/chat" `
  -ContentType "application/json" `
  -Body '{"message":"Hello Mave"}'
```

Example using curl:

```bash
curl -X POST http://localhost:5002/api/assistant/chat \
  -H "Content-Type: application/json" \
  -d "{\"message\":\"Hello Mave\"}"
```

Success response:

```json
{
  "response": "Hello. I am Mave...",
  "provider": "ollama",
  "model": "qwen3:4b",
  "conversationId": "f85c0793-7c79-4c9f-97d8-babfcb50f02d",
  "timestamp": "2026-08-02T22:00:00Z"
}
```

Continue a conversation:

```json
{
  "message": "What did I just ask?",
  "conversationId": "f85c0793-7c79-4c9f-97d8-babfcb50f02d"
}
```

## Providers

```http
GET /api/assistant/providers
```

Example:

```powershell
Invoke-RestMethod "http://localhost:5002/api/assistant/providers"
```

Response:

```json
{
  "selectedProvider": "ollama",
  "providers": [
    {
      "name": "anthropic",
      "model": "claude-3-5-haiku-latest",
      "selected": false,
      "available": false
    },
    {
      "name": "ollama",
      "model": "qwen3:4b",
      "selected": true,
      "available": true
    }
  ]
}
```

Availability checks are intentionally lightweight. Anthropic status is based on configuration presence and does not send a completion request.

## Assistant health

```http
GET /api/assistant/health
```

Example:

```powershell
Invoke-RestMethod "http://localhost:5002/api/assistant/health"
```

Response:

```json
{
  "status": "UP",
  "application": "jarvis-assistant",
  "selectedProvider": "ollama",
  "providerAvailable": true,
  "timestamp": "2026-08-02T22:00:00Z"
}
```

Note: the current health response uses `jarvis-assistant` as the application label even though the configured assistant name is `Mave`.

## Actuator health

```http
GET /actuator/health
```

Example:

```powershell
Invoke-RestMethod "http://localhost:5002/actuator/health"
```

## Error response

All handled API errors use this shape:

```json
{
  "timestamp": "2026-08-02T22:00:00Z",
  "status": 503,
  "error": "Provider unavailable",
  "message": "The selected Ollama provider is not available.",
  "path": "/api/assistant/chat"
}
```

Common statuses:

| Status | Cause |
| --- | --- |
| `400` | Invalid JSON, blank message, missing message, oversized message, or unknown provider. |
| `503` | Selected provider is unavailable or missing required configuration. |
| `504` | AI provider request timed out. |
| `500` | Unexpected server error. |
