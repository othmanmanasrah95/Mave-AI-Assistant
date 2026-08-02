package com.mave.assistant.assistant;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.conversation.ConversationMessage;
import com.mave.assistant.conversation.ConversationStore;
import com.mave.assistant.dto.AssistantRequest;
import com.mave.assistant.dto.AssistantResponse;
import com.mave.assistant.exception.InvalidAiResponseException;
import com.mave.assistant.provider.AiProvider;
import com.mave.assistant.provider.AiProviderRequest;
import com.mave.assistant.provider.AiProviderResponse;
import com.mave.assistant.provider.AiProviderRouter;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DefaultAssistantService implements AssistantService {

	private final AssistantProperties properties;

	private final ConversationStore conversationStore;

	private final AiProviderRouter providerRouter;

	public DefaultAssistantService(AssistantProperties properties, ConversationStore conversationStore,
			AiProviderRouter providerRouter) {
		this.properties = properties;
		this.conversationStore = conversationStore;
		this.providerRouter = providerRouter;
	}

	@Override
	public AssistantResponse chat(AssistantRequest request) {
		String conversationId = StringUtils.hasText(request.conversationId())
				? request.conversationId()
				: UUID.randomUUID().toString();

		List<ConversationMessage> history = this.conversationStore.getRecentMessages(conversationId,
				this.properties.getConversation().getMaxHistoryMessages());
		ConversationMessage userMessage = ConversationMessage.user(request.message());

		List<ConversationMessage> providerMessages = new ArrayList<>(history);
		providerMessages.add(userMessage);

		AiProvider provider = this.providerRouter.selectedProvider();
		AiProviderResponse providerResponse = provider
			.generate(new AiProviderRequest(this.properties.getSystemPrompt(), List.copyOf(providerMessages)));
		if (providerResponse == null || !StringUtils.hasText(providerResponse.content())) {
			throw new InvalidAiResponseException("The selected AI provider returned an empty response.");
		}

		this.conversationStore.addMessage(conversationId, userMessage);
		this.conversationStore.addMessage(conversationId, ConversationMessage.assistant(providerResponse.content().trim()));

		return new AssistantResponse(providerResponse.content().trim(), providerResponse.provider(), providerResponse.model(),
				conversationId, Instant.now());
	}

}
