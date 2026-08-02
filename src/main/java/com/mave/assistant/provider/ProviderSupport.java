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
import org.springframework.ai.chat.prompt.Prompt;

final class ProviderSupport {

	private ProviderSupport() {
	}

	static AiProviderResponse generateWithTimeout(AiProvider provider, ChatModel chatModel, AiProviderRequest request,
			AssistantProperties properties) {
		Prompt prompt = new Prompt(toSpringMessages(request));
		CompletableFuture<ChatResponse> future = CompletableFuture.supplyAsync(() -> chatModel.call(prompt));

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

}
