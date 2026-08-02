package com.mave.assistant.provider;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.ProviderUnavailableException;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AnthropicAiProvider implements AiProvider {

	static final String NAME = "anthropic";

	private final ObjectProvider<AnthropicChatModel> chatModel;

	private final AssistantProperties properties;

	private final String modelName;

	private final String apiKey;

	public AnthropicAiProvider(ObjectProvider<AnthropicChatModel> chatModel, AssistantProperties properties,
			@Value("${spring.ai.anthropic.chat.model}") String modelName,
			@Value("${spring.ai.anthropic.api-key:}") String apiKey) {
		this.chatModel = chatModel;
		this.properties = properties;
		this.modelName = modelName;
		this.apiKey = apiKey;
	}

	@Override
	public String getName() {
		return NAME;
	}

	@Override
	public String getModelName() {
		return this.modelName;
	}

	@Override
	public boolean isAvailable() {
		return StringUtils.hasText(this.apiKey);
	}

	@Override
	public AiProviderResponse generate(AiProviderRequest request) {
		if (!StringUtils.hasText(this.apiKey)) {
			throw new ProviderUnavailableException("The selected Anthropic provider is missing ANTHROPIC_API_KEY.");
		}
		AnthropicChatModel model = this.chatModel.getIfAvailable();
		if (model == null) {
			throw new ProviderUnavailableException("The selected Anthropic provider is not configured.");
		}
		return ProviderSupport.generateWithTimeout(this, model, request, this.properties);
	}

}
