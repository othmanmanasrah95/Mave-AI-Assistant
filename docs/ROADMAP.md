# Roadmap

This roadmap records intended direction without treating future features as implemented.

## Phase 1: Text assistant foundation

Status: implemented.

Scope:

- Text chat API
- Ollama provider
- Anthropic provider
- Configuration-based provider selection
- Provider abstraction
- In-memory conversation history
- Validation
- API error handling
- Provider status
- Health endpoints
- Tests
- Setup documentation

## Phase 2: Voice input and output

Status: planned.

Possible scope:

- Audio input endpoint
- Speech-to-text provider abstraction
- Text-to-speech provider abstraction
- Audio format validation
- Voice response metadata

Non-negotiable design point: voice features should be added as separate boundaries and should not pollute the text chat provider abstraction.

## Phase 3: Wake-word and local interaction loop

Status: planned.

Possible scope:

- Wake-word detection integration
- Local capture loop
- Configurable activation phrase
- Safe cancellation/timeout behavior

This phase may involve client-side or desktop components outside the Spring Boot API.

## Phase 4: Memory

Status: planned.

Possible scope:

- Durable conversation storage
- User-controlled memory retention
- Memory deletion/export APIs
- Database-backed `ConversationStore`

Privacy and deletion behavior should be designed before persistence is added.

## Phase 5: Tools and computer actions

Status: planned.

Possible scope:

- Explicitly approved tool execution
- Tool registry
- Permission model
- Audit logs
- Sandboxed execution

This must be designed carefully. Assistant text must never directly execute operating-system commands.

## Phase 6: Retrieval and knowledge

Status: planned.

Possible scope:

- Document ingestion
- Retrieval abstraction
- Vector database integration
- Source-grounded answers

This should be added after the core assistant and memory boundaries are stable.

## Current non-goals

- No frontend UI.
- No authentication.
- No database.
- No RAG.
- No vector database.
- No autonomous agents.
- No OS command execution.
- No file access through assistant prompts.
