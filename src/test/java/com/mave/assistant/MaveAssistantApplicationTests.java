package com.mave.assistant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = { "assistant.ai.provider=ollama", "spring.ai.model.chat=ollama",
		"spring.ai.anthropic.api-key=" })
class MaveAssistantApplicationTests {

	@Test
	void contextLoadsWithOllamaSelectedAndNoAnthropicApiKey() {
	}

}
