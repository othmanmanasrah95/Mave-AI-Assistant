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
import com.mave.assistant.tool.pending.PendingAction;
import com.mave.assistant.tool.pending.PendingActionStore;
import com.mave.assistant.tool.spring.AssistantToolCallbackFactory;
import com.mave.assistant.dto.PendingActionResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DefaultAssistantService implements AssistantService {

	private final AssistantProperties properties;

	private final ConversationStore conversationStore;

	private final AiProviderRouter providerRouter;

	private final AssistantToolCallbackFactory toolCallbackFactory;

	private final PendingActionStore pendingActionStore;

	public DefaultAssistantService(AssistantProperties properties, ConversationStore conversationStore,
			AiProviderRouter providerRouter, AssistantToolCallbackFactory toolCallbackFactory,
			PendingActionStore pendingActionStore) {
		this.properties = properties;
		this.conversationStore = conversationStore;
		this.providerRouter = providerRouter;
		this.toolCallbackFactory = toolCallbackFactory;
		this.pendingActionStore = pendingActionStore;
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
		String requestId = UUID.randomUUID().toString();
		String providerName = StringUtils.hasText(provider.getName()) ? provider.getName() : "unknown";
		AiProviderResponse providerResponse = provider
			.generate(new AiProviderRequest(systemPromptWithToolRules(), List.copyOf(providerMessages),
					this.toolCallbackFactory.enabledToolCallbacks(),
					Map.of("conversationId", conversationId, "requestId", requestId, "provider", providerName)));
		if (providerResponse == null || !StringUtils.hasText(providerResponse.content())) {
			throw new InvalidAiResponseException("The selected AI provider returned an empty response.");
		}

		this.conversationStore.addMessage(conversationId, userMessage);
		this.conversationStore.addMessage(conversationId, ConversationMessage.assistant(providerResponse.content().trim()));

		PendingActionResponse pendingAction = this.pendingActionStore.findLatestPendingForRequest(requestId)
			.map(DefaultAssistantService::toPendingActionResponse)
			.orElse(null);
		return new AssistantResponse(providerResponse.content().trim(), providerResponse.provider(), providerResponse.model(),
				conversationId, Instant.now(), pendingAction);
	}

	private String systemPromptWithToolRules() {
		return this.properties.getSystemPrompt() + """

				Safe assistant tool rules:
				Use available tools only when they are relevant.
				Never claim a tool or computer action succeeded unless the application returned a successful result.
				Read-only tools may be used directly.
				Actions that affect the computer require user confirmation.
				When an action is pending confirmation, clearly tell the user what is waiting for approval.
				Never invent tool results.
				Never request arbitrary shell commands, executable paths, file paths, credentials, or hidden system information.
				""";
	}

	public static PendingActionResponse toPendingActionResponse(PendingAction action) {
		return new PendingActionResponse(action.id(), action.toolId(), action.displayName(), action.summary(),
				action.safeParameters(), action.expiresAt(), action.status().name());
	}

}
