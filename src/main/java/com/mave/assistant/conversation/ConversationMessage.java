package com.mave.assistant.conversation;

import java.time.Instant;

public record ConversationMessage(ConversationRole role, String content, Instant timestamp) {

	public static ConversationMessage user(String content) {
		return new ConversationMessage(ConversationRole.USER, content, Instant.now());
	}

	public static ConversationMessage assistant(String content) {
		return new ConversationMessage(ConversationRole.ASSISTANT, content, Instant.now());
	}

}
