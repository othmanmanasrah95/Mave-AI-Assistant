# Architecture

`mave-assistant` uses a layered Spring Boot architecture. Phase 1 is intentionally text-only and keeps provider-specific code behind an application-level abstraction.

## Runtime flow

```text
HTTP client
  -> AssistantController
  -> AssistantService
  -> ConversationStore
  -> AiProviderRouter
  -> AiProvider
  -> Spring AI ChatModel
  -> Ollama or Anthropic
```

## Packages

```text
com.mave.assistant
├── assistant      # Application service boundary
├── config         # Strongly typed application configuration
├── controller     # REST endpoints
├── conversation   # In-memory conversation storage
├── dto            # API request/response records
├── exception      # Application exceptions and global API error handling
└── provider       # Provider abstraction, router, and provider implementations
```

## Key components

### `AssistantController`

Exposes the REST API under `/api/assistant`. Controllers are kept thin and delegate business logic to `AssistantService`.

### `DefaultAssistantService`

Handles the main chat workflow:

1. Reuses the request `conversationId` or generates a UUID.
2. Loads recent messages from `ConversationStore`.
3. Adds the new user message.
4. Calls the selected provider through `AiProviderRouter`.
5. Stores the user message and assistant response.
6. Returns a structured API response.

### `ConversationStore`

Defines the conversation persistence boundary. Phase 1 uses `InMemoryConversationStore`, backed by `ConcurrentHashMap` and `ConcurrentLinkedDeque`.

This is intentionally replaceable in a later phase if durable memory is added.

### `AiProvider`

Application-level abstraction for model providers:

```java
String getName();
String getModelName();
boolean isAvailable();
AiProviderResponse generate(AiProviderRequest request);
```

The rest of the application does not call Ollama or Anthropic-specific classes directly.

### `AiProviderRouter`

Reads the selected provider from `assistant.ai.provider`, validates that the provider exists, checks availability, and returns the selected `AiProvider`.

## Provider implementations

### Ollama

`OllamaAiProvider` uses Spring AI’s `OllamaChatModel`. Availability uses a lightweight `GET /api/tags` request against the configured Ollama base URL.

### Anthropic

`AnthropicAiProvider` uses Spring AI’s `AnthropicChatModel`. Availability is based on the presence of `ANTHROPIC_API_KEY`; it does not make a paid completion call for status checks.

## Error handling

`GlobalExceptionHandler` returns one consistent response shape for validation errors, provider errors, AI timeouts, malformed JSON, and unexpected errors.

Stack traces and credentials are not returned to clients.

## Future-phase boundaries

The current architecture is prepared for later additions without implementing them prematurely:

- Durable conversation memory can replace `ConversationStore`.
- Speech-to-text and text-to-speech can be added as separate service boundaries.
- Wake-word detection should stay outside the HTTP chat flow.
- Tool execution must be added behind explicit safety boundaries and must not be mixed into Phase 1 provider routing.
