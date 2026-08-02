package com.mave.assistant.conversation;

import java.util.List;

public interface ConversationStore {

	List<ConversationMessage> getRecentMessages(String conversationId, int maximumMessages);

	void addMessage(String conversationId, ConversationMessage message);

}
