package com.mave.assistant.provider;

import com.mave.assistant.conversation.ConversationMessage;
import java.util.List;
import java.util.Map;
import org.springframework.ai.tool.ToolCallback;

public record AiProviderRequest(String systemPrompt, List<ConversationMessage> messages, List<ToolCallback> toolCallbacks,
		Map<String, Object> toolContext) {

	public AiProviderRequest(String systemPrompt, List<ConversationMessage> messages) {
		this(systemPrompt, messages, List.of(), Map.of());
	}

}
