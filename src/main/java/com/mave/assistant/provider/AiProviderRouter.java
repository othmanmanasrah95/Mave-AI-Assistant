package com.mave.assistant.provider;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.InvalidProviderException;
import com.mave.assistant.exception.ProviderUnavailableException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class AiProviderRouter {

	private final AssistantProperties properties;

	private final Map<String, AiProvider> providers;

	public AiProviderRouter(AssistantProperties properties, List<AiProvider> providers) {
		this.properties = properties;
		this.providers = providers.stream()
			.collect(Collectors.toUnmodifiableMap(provider -> normalize(provider.getName()), Function.identity()));
	}

	public AiProvider selectedProvider() {
		String selectedProviderName = selectedProviderName();
		AiProvider provider = this.providers.get(selectedProviderName);
		if (provider == null) {
			throw new InvalidProviderException("Unknown AI provider configured: " + selectedProviderName);
		}
		if (!provider.isAvailable()) {
			if (AnthropicAiProvider.NAME.equals(provider.getName())) {
				throw new ProviderUnavailableException(
						"The selected Anthropic provider is missing ANTHROPIC_API_KEY.");
			}
			throw new ProviderUnavailableException(
					"The selected " + provider.getName() + " provider is not available.");
		}
		return provider;
	}

	public String selectedProviderName() {
		return normalize(this.properties.getAi().getProvider());
	}

	public List<AiProvider> providers() {
		return this.providers.values()
			.stream()
			.sorted(Comparator.comparing(AiProvider::getName))
			.toList();
	}

	private static String normalize(String providerName) {
		return providerName == null ? "" : providerName.trim().toLowerCase(Locale.ROOT);
	}

}
