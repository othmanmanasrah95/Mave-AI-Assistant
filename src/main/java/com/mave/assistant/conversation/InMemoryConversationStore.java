package com.mave.assistant.conversation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.stereotype.Component;

@Component
public class InMemoryConversationStore implements ConversationStore {

	private final ConcurrentHashMap<String, ConcurrentLinkedDeque<ConversationMessage>> conversations =
			new ConcurrentHashMap<>();

	@Override
	public List<ConversationMessage> getRecentMessages(String conversationId, int maximumMessages) {
		ConcurrentLinkedDeque<ConversationMessage> messages = this.conversations.get(conversationId);
		if (messages == null || maximumMessages <= 0) {
			return List.of();
		}

		List<ConversationMessage> snapshot = new ArrayList<>(messages);
		int fromIndex = Math.max(0, snapshot.size() - maximumMessages);
		return List.copyOf(snapshot.subList(fromIndex, snapshot.size()));
	}

	@Override
	public void addMessage(String conversationId, ConversationMessage message) {
		this.conversations.computeIfAbsent(conversationId, ignored -> new ConcurrentLinkedDeque<>()).addLast(message);
	}

}
