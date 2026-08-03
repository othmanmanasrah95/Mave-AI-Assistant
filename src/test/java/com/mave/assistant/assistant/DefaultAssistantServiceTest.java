package com.mave.assistant.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.conversation.ConversationMessage;
import com.mave.assistant.conversation.InMemoryConversationStore;
import com.mave.assistant.dto.AssistantRequest;
import com.mave.assistant.dto.AssistantResponse;
import com.mave.assistant.exception.InvalidAiResponseException;
import com.mave.assistant.provider.AiProvider;
import com.mave.assistant.provider.AiProviderRequest;
import com.mave.assistant.provider.AiProviderResponse;
import com.mave.assistant.provider.AiProviderRouter;
import com.mave.assistant.tool.pending.PendingActionStore;
import com.mave.assistant.tool.spring.AssistantToolCallbackFactory;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class DefaultAssistantServiceTest {

	private final AssistantProperties properties = new AssistantProperties();

	private final InMemoryConversationStore conversationStore = new InMemoryConversationStore();

	private final AiProvider provider = Mockito.mock(AiProvider.class);

	private final AiProviderRouter router = Mockito.mock(AiProviderRouter.class);

	private final AssistantToolCallbackFactory toolCallbackFactory = Mockito.mock(AssistantToolCallbackFactory.class);

	private final PendingActionStore pendingActionStore = Mockito.mock(PendingActionStore.class);

	@Test
	void generatesNewConversationIdWhenAbsent() {
		stubProvider();
		AssistantService service = service();

		AssistantResponse response = service.chat(new AssistantRequest("Hello", null));

		assertThat(response.conversationId()).isNotBlank();
	}

	@Test
	void reusesExistingConversationId() {
		stubProvider();
		AssistantService service = service();

		AssistantResponse response = service.chat(new AssistantRequest("Hello", "conversation-1"));

		assertThat(response.conversationId()).isEqualTo("conversation-1");
	}

	@Test
	void storesUserAndAssistantMessages() {
		stubProvider();
		AssistantService service = service();

		service.chat(new AssistantRequest("Hello", "conversation-1"));

		List<ConversationMessage> messages = this.conversationStore.getRecentMessages("conversation-1", 10);
		assertThat(messages).extracting(ConversationMessage::content).containsExactly("Hello", "Hi there");
	}

	@Test
	void limitsConversationHistoryPassedToProvider() {
		this.properties.getConversation().setMaxHistoryMessages(2);
		stubProvider();
		this.conversationStore.addMessage("conversation-1", ConversationMessage.user("old-1"));
		this.conversationStore.addMessage("conversation-1", ConversationMessage.assistant("old-2"));
		this.conversationStore.addMessage("conversation-1", ConversationMessage.user("recent-1"));
		this.conversationStore.addMessage("conversation-1", ConversationMessage.assistant("recent-2"));
		AssistantService service = service();

		service.chat(new AssistantRequest("new", "conversation-1"));

		ArgumentCaptor<AiProviderRequest> captor = ArgumentCaptor.forClass(AiProviderRequest.class);
		verify(this.provider).generate(captor.capture());
		assertThat(captor.getValue().messages()).extracting(ConversationMessage::content)
			.containsExactly("recent-1", "recent-2", "new");
	}

	@Test
	void selectedProviderIsCalledAndMetadataReturned() {
		stubProvider();
		AssistantService service = service();

		AssistantResponse response = service.chat(new AssistantRequest("Hello", null));

		verify(this.router).selectedProvider();
		verify(this.provider).generate(any(AiProviderRequest.class));
		assertThat(response.provider()).isEqualTo("ollama");
		assertThat(response.model()).isEqualTo("qwen3:4b");
		assertThat(response.response()).isEqualTo("Hi there");
	}

	@Test
	void blankProviderResponseIsRejectedBeforeStoringConversationMessages() {
		when(this.router.selectedProvider()).thenReturn(this.provider);
		when(this.provider.generate(any(AiProviderRequest.class))).thenReturn(new AiProviderResponse("   ", "ollama",
				"qwen3:4b"));
		AssistantService service = service();

		assertThatThrownBy(() -> service.chat(new AssistantRequest("Hello", "conversation-1")))
			.isInstanceOf(InvalidAiResponseException.class);

		assertThat(this.conversationStore.getRecentMessages("conversation-1", 10)).isEmpty();
	}

	private AssistantService service() {
		when(this.toolCallbackFactory.enabledToolCallbacks()).thenReturn(List.of());
		when(this.pendingActionStore.findLatestPendingForRequest(any())).thenReturn(Optional.empty());
		return new DefaultAssistantService(this.properties, this.conversationStore, this.router, this.toolCallbackFactory,
				this.pendingActionStore);
	}

	private void stubProvider() {
		when(this.router.selectedProvider()).thenReturn(this.provider);
		when(this.provider.generate(any(AiProviderRequest.class)))
			.thenReturn(new AiProviderResponse("Hi there", "ollama", "qwen3:4b"));
	}

}
