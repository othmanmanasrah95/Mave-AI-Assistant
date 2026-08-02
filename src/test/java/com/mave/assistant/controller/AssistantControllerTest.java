package com.mave.assistant.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mave.assistant.assistant.AssistantService;
import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.dto.AssistantResponse;
import com.mave.assistant.exception.GlobalExceptionHandler;
import com.mave.assistant.exception.ProviderUnavailableException;
import com.mave.assistant.provider.AiProviderRouter;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.test.web.servlet.MockMvc;

class AssistantControllerTest {

	private MockMvc mockMvc;

	private final AssistantService assistantService = org.mockito.Mockito.mock(AssistantService.class);

	private final AiProviderRouter providerRouter = org.mockito.Mockito.mock(AiProviderRouter.class);

	private final AssistantProperties properties = new AssistantProperties();

	@BeforeEach
	void setUp() {
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();
		this.mockMvc = MockMvcBuilders
			.standaloneSetup(new AssistantController(this.assistantService, this.providerRouter, this.properties))
			.setControllerAdvice(new GlobalExceptionHandler())
			.setValidator(validator)
			.build();
	}

	@Test
	void validChatRequestReturnsSuccess() throws Exception {
		when(this.assistantService.chat(any())).thenReturn(
				new AssistantResponse("Hello. I am Jarvis.", "ollama", "qwen3:4b", "conversation-1", Instant.now()));

		this.mockMvc.perform(post("/api/assistant/chat").contentType(MediaType.APPLICATION_JSON)
			.content("{\"message\":\"Hello Jarvis\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.response").value("Hello. I am Jarvis."))
			.andExpect(jsonPath("$.provider").value("ollama"))
			.andExpect(jsonPath("$.model").value("qwen3:4b"))
			.andExpect(jsonPath("$.conversationId").value("conversation-1"));
	}

	@Test
	void blankMessageReturnsBadRequest() throws Exception {
		this.mockMvc.perform(post("/api/assistant/chat").contentType(MediaType.APPLICATION_JSON)
			.content("{\"message\":\"   \"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.error").value("Invalid request"))
			.andExpect(jsonPath("$.message", containsString("message")));
	}

	@Test
	void missingMessageReturnsBadRequest() throws Exception {
		this.mockMvc.perform(post("/api/assistant/chat").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.error").value("Invalid request"));
	}

	@Test
	void overlyLongMessageReturnsBadRequest() throws Exception {
		String message = "x".repeat(10001);

		this.mockMvc.perform(post("/api/assistant/chat").contentType(MediaType.APPLICATION_JSON)
			.content("{\"message\":\"" + message + "\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.message", containsString("10000")));
	}

	@Test
	void providerUnavailableReturnsServiceUnavailable() throws Exception {
		when(this.assistantService.chat(any()))
			.thenThrow(new ProviderUnavailableException("The selected Ollama provider is not reachable."));

		this.mockMvc.perform(post("/api/assistant/chat").contentType(MediaType.APPLICATION_JSON)
			.content("{\"message\":\"Hello\"}"))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.status").value(503))
			.andExpect(jsonPath("$.error").value("Provider unavailable"))
			.andExpect(jsonPath("$.path").value("/api/assistant/chat"));
	}

}
