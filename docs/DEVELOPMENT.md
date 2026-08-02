# Development Guide

## Java requirement

Use Java 21 or newer.

Check your active Java version:

```powershell
java -version
.\mvnw.cmd -version
```

If Maven shows Java 8, Spring Boot will fail with a class-file-version error.

Temporary PowerShell fix using IntelliJ's bundled runtime:

```powershell
$env:JAVA_HOME="C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.3\jbr"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
```

Preferred long-term fix: install a JDK 21 distribution and set `JAVA_HOME` permanently.

## Run the app

With Ollama:

```powershell
ollama serve
ollama pull qwen3:4b

$env:ASSISTANT_AI_PROVIDER="ollama"
.\mvnw.cmd spring-boot:run
```

The app starts on:

```text
http://localhost:5002
```

## Run tests

```powershell
.\mvnw.cmd test
```

Tests do not require a real Ollama server or Anthropic account.

## Compile only

```powershell
.\mvnw.cmd compile
```

## Coding rules

- Use constructor injection.
- Keep controllers thin.
- Keep provider-specific code behind `AiProvider`.
- Do not expose Spring AI internals through API DTOs.
- Do not log API keys or authorization headers.
- Do not add Phase 2 features until their phase starts.
- Do not execute OS commands from assistant responses.
- Do not add persistence until the memory/storage phase.

## Adding a new provider later

1. Create a new `AiProvider` implementation.
2. Make `getName()` return the configuration provider name.
3. Read model/provider settings from configuration, not hard-coded Java values.
4. Add safe availability checks.
5. Translate provider failures into application exceptions.
6. Add router, service, and controller tests.

The existing `AiProviderRouter` will pick up provider beans automatically by name.

## Adding durable memory later

Keep the existing `ConversationStore` interface. Replace or complement `InMemoryConversationStore` with a persistent implementation.

Do not change controller contracts just to change storage.

## Local troubleshooting

### Java class-file-version error

Cause: Maven is running on Java 8.

Fix: set `JAVA_HOME` to JDK 21+.

### Ollama unavailable

Cause: Ollama is not running, the model is missing, or the base URL is wrong.

Fix:

```powershell
ollama serve
ollama pull qwen3:4b
```

### Anthropic unavailable

Cause: `ASSISTANT_AI_PROVIDER=anthropic` but `ANTHROPIC_API_KEY` is empty.

Fix:

```powershell
$env:ANTHROPIC_API_KEY="your-real-api-key"
```
