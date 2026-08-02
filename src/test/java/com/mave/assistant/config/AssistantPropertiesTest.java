package com.mave.assistant.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AssistantPropertiesTest {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(PropertiesConfiguration.class)
		.withPropertyValues("assistant.name=Jarvis", "assistant.ai.provider=anthropic",
				"assistant.ai.request-timeout=15s", "assistant.conversation.max-history-messages=7");

	@Test
	void propertiesBindCorrectly() {
		this.contextRunner.run(context -> {
			AssistantProperties properties = context.getBean(AssistantProperties.class);
			assertThat(properties.getName()).isEqualTo("Jarvis");
			assertThat(properties.getAi().getProvider()).isEqualTo("anthropic");
			assertThat(properties.getAi().getRequestTimeout()).hasSeconds(15);
			assertThat(properties.getConversation().getMaxHistoryMessages()).isEqualTo(7);
		});
	}

	@EnableConfigurationProperties(AssistantProperties.class)
	static class PropertiesConfiguration {
	}

}
