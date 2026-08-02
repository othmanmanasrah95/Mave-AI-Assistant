package com.mave.assistant.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "assistant")
public class AssistantProperties {

	@NotBlank
	private String name = "Jarvis";

	@NotBlank
	private String systemPrompt = """
			You are Jarvis, a helpful, concise, and reliable personal AI assistant.
			Clearly say when you do not know something.
			Never claim that an action was completed unless the application actually completed it.
			""";

	@Valid
	private Ai ai = new Ai();

	@Valid
	private Conversation conversation = new Conversation();

	public String getName() {
		return this.name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getSystemPrompt() {
		return this.systemPrompt;
	}

	public void setSystemPrompt(String systemPrompt) {
		this.systemPrompt = systemPrompt;
	}

	public Ai getAi() {
		return this.ai;
	}

	public void setAi(Ai ai) {
		this.ai = ai;
	}

	public Conversation getConversation() {
		return this.conversation;
	}

	public void setConversation(Conversation conversation) {
		this.conversation = conversation;
	}

	public static class Ai {

		@NotBlank
		private String provider = "ollama";

		@NotNull
		private Duration requestTimeout = Duration.ofSeconds(60);

		public String getProvider() {
			return this.provider;
		}

		public void setProvider(String provider) {
			this.provider = provider;
		}

		public Duration getRequestTimeout() {
			return this.requestTimeout;
		}

		public void setRequestTimeout(Duration requestTimeout) {
			this.requestTimeout = requestTimeout;
		}

	}

	public static class Conversation {

		@Min(1)
		private int maxHistoryMessages = 20;

		public int getMaxHistoryMessages() {
			return this.maxHistoryMessages;
		}

		public void setMaxHistoryMessages(int maxHistoryMessages) {
			this.maxHistoryMessages = maxHistoryMessages;
		}

	}

}
