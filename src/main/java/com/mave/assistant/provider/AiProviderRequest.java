package com.mave.assistant.provider;

import com.mave.assistant.conversation.ConversationMessage;
import java.util.List;

public record AiProviderRequest(String systemPrompt, List<ConversationMessage> messages) {
}
