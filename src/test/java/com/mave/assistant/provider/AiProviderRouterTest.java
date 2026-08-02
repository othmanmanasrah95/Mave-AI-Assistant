package com.mave.assistant.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.InvalidProviderException;
import com.mave.assistant.exception.ProviderUnavailableException;
import java.util.List;
import org.junit.jupiter.api.Test;

class AiProviderRouterTest {

	@Test
	void ollamaIsSelectedByDefault() {
		AssistantProperties properties = new AssistantProperties();
		AiProviderRouter router = new AiProviderRouter(properties,
				List.of(provider("ollama", true), provider("anthropic", true)));

		assertThat(router.selectedProvider().getName()).isEqualTo("ollama");
	}

	@Test
	void anthropicIsSelectedWhenConfigured() {
		AssistantProperties properties = new AssistantProperties();
		properties.getAi().setProvider("anthropic");
		AiProviderRouter router = new AiProviderRouter(properties,
				List.of(provider("ollama", true), provider("anthropic", true)));

		assertThat(router.selectedProvider().getName()).isEqualTo("anthropic");
	}

	@Test
	void unknownProviderIsRejected() {
		AssistantProperties properties = new AssistantProperties();
		properties.getAi().setProvider("unknown");
		AiProviderRouter router = new AiProviderRouter(properties, List.of(provider("ollama", true)));

		assertThatThrownBy(router::selectedProvider).isInstanceOf(InvalidProviderException.class)
			.hasMessageContaining("unknown");
	}

	@Test
	void unavailableSelectedProviderProducesClearException() {
		AssistantProperties properties = new AssistantProperties();
		AiProviderRouter router = new AiProviderRouter(properties, List.of(provider("ollama", false)));

		assertThatThrownBy(router::selectedProvider).isInstanceOf(ProviderUnavailableException.class)
			.hasMessageContaining("not available");
	}

	@Test
	void missingAnthropicKeyProducesClearException() {
		AssistantProperties properties = new AssistantProperties();
		properties.getAi().setProvider("anthropic");
		AiProviderRouter router = new AiProviderRouter(properties, List.of(provider("anthropic", false)));

		assertThatThrownBy(router::selectedProvider).isInstanceOf(ProviderUnavailableException.class)
			.hasMessageContaining("ANTHROPIC_API_KEY");
	}

	private AiProvider provider(String name, boolean available) {
		return new AiProvider() {
			@Override
			public String getName() {
				return name;
			}

			@Override
			public String getModelName() {
				return name + "-model";
			}

			@Override
			public boolean isAvailable() {
				return available;
			}

			@Override
			public AiProviderResponse generate(AiProviderRequest request) {
				return new AiProviderResponse("ok", name, getModelName());
			}
		};
	}

}
