package com.mave.assistant.provider;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.conversation.ConversationMessage;
import com.mave.assistant.conversation.ConversationRole;
import com.mave.assistant.exception.AiRequestException;
import com.mave.assistant.exception.ProviderUnavailableException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.util.CollectionUtils;

final class ProviderSupport {

	private static final ToolCallingManager TOOL_CALLING_MANAGER = ToolCallingManager.builder().build();

	private ProviderSupport() {
	}

	static AiProviderResponse generateWithTimeout(AiProvider provider, ChatModel chatModel, AiProviderRequest request,
			AssistantProperties properties) {
		Prompt prompt = toPrompt(provider, chatModel, request);
		CompletableFuture<ChatResponse> future = CompletableFuture
			.supplyAsync(() -> callWithBoundedTools(chatModel, prompt, properties));

		try {
			ChatResponse response = future.get(properties.getAi().getRequestTimeout().toMillis(), TimeUnit.MILLISECONDS);
			String content = response.getResult().getOutput().getText();
			return new AiProviderResponse(content, provider.getName(), provider.getModelName());
		}
		catch (TimeoutException ex) {
			future.cancel(true);
			throw new AiRequestException("AI provider request timed out.", ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new AiRequestException("AI provider request was interrupted.", ex);
		}
		catch (ExecutionException ex) {
			throw new ProviderUnavailableException(
					"The selected " + provider.getName() + " provider failed to generate a response.", ex);
		}
	}

	private static ChatResponse callWithBoundedTools(ChatModel chatModel, Prompt initialPrompt,
			AssistantProperties properties) {
		Prompt prompt = initialPrompt;
		ChatResponse response = chatModel.call(prompt);
		int executedToolCalls = 0;
		int actionProposals = 0;
		while (hasToolCalls(response)) {
			int requestedCalls = response.getResult().getOutput().getToolCalls().size();
			executedToolCalls += requestedCalls;
			actionProposals += (int) response.getResult()
				.getOutput()
				.getToolCalls()
				.stream()
				.filter(toolCall -> "applications_request_open".equals(toolCall.name()))
				.count();
			if (executedToolCalls > properties.getTools().getMaxReadOnlyToolCallsPerRequest()
					+ properties.getTools().getMaxActionProposalsPerRequest()
					|| actionProposals > properties.getTools().getMaxActionProposalsPerRequest()) {
				throw new com.mave.assistant.exception.InvalidAiResponseException(
						"The selected AI provider requested too many tool calls.");
			}
			ToolExecutionResult toolExecutionResult = TOOL_CALLING_MANAGER.executeToolCalls(prompt, response);
			if (toolExecutionResult.returnDirect()) {
				return new ChatResponse(ToolExecutionResult.buildGenerations(toolExecutionResult),
						response.getMetadata());
			}
			prompt = new Prompt(toolExecutionResult.conversationHistory(), prompt.getOptions());
			response = chatModel.call(prompt);
		}
		return response;
	}

	private static boolean hasToolCalls(ChatResponse response) {
		return response != null && response.getResult() != null && response.getResult().getOutput() != null
				&& !CollectionUtils.isEmpty(response.getResult().getOutput().getToolCalls());
	}

	private static List<Message> toSpringMessages(AiProviderRequest request) {
		List<Message> messages = new ArrayList<>();
		messages.add(new SystemMessage(request.systemPrompt()));

		for (ConversationMessage message : request.messages()) {
			if (message.role() == ConversationRole.USER) {
				messages.add(new UserMessage(message.content()));
			}
			else if (message.role() == ConversationRole.ASSISTANT) {
				messages.add(new AssistantMessage(message.content()));
			}
		}

		return messages;
	}

	private static Prompt toPrompt(AiProvider provider, ChatModel chatModel, AiProviderRequest request) {
		List<Message> messages = toSpringMessages(request);
		if (request.toolCallbacks() == null || request.toolCallbacks().isEmpty()) {
			return new Prompt(messages);
		}
		ChatOptions modelOptions = chatModel.getOptions();
		ToolCallingChatOptions options = modelOptions instanceof ToolCallingChatOptions toolCallingOptions
				? toolCallingOptions.mutate()
					.model(provider.getModelName())
					.toolCallbacks(request.toolCallbacks())
					.toolContext(request.toolContext())
					.build()
				: ToolCallingChatOptions.builder()
					.model(provider.getModelName())
					.toolCallbacks(request.toolCallbacks())
					.toolContext(request.toolContext())
					.build();
		return new Prompt(messages, options);
	}

}
