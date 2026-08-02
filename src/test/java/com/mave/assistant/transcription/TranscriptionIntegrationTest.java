package com.mave.assistant.transcription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

@SpringBootTest(properties = { "assistant.ai.provider=ollama", "spring.ai.model.chat=ollama",
		"spring.ai.anthropic.api-key=", "server.port=5002" })
class TranscriptionIntegrationTest {

	private static HttpServer whisperServer;

	private static volatile String lastWhisperRequest;

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;

	@BeforeEach
	void setUpMockMvc() {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
	}

	@DynamicPropertySource
	static void whisperProperties(DynamicPropertyRegistry registry) throws IOException {
		if (whisperServer == null) {
			whisperServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			whisperServer.setExecutor(Executors.newSingleThreadExecutor());
			whisperServer.createContext("/inference", TranscriptionIntegrationTest::handleInference);
			whisperServer.createContext("/health", exchange -> respond(exchange, 200, "{\"status\":\"ok\"}"));
			whisperServer.start();
		}
		registry.add("assistant.transcription.whisper.base-url",
				() -> "http://127.0.0.1:" + whisperServer.getAddress().getPort());
	}

	@AfterAll
	static void stopServer() {
		if (whisperServer != null) {
			whisperServer.stop(0);
		}
	}

	@Test
	void multipartUploadFlowsThroughMaveToMockWhisper() throws Exception {
		MockMultipartFile audio = new MockMultipartFile("audio", "sample.wav", "audio/wav", wav());

		this.mockMvc.perform(multipart("/api/assistant/transcribe").file(audio).param("language", "auto"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.transcript").value("Hello Mave"))
			.andExpect(jsonPath("$.requestedLanguage").value("auto"))
			.andExpect(jsonPath("$.detectedLanguage").value("en"))
			.andExpect(jsonPath("$.assistant").value("Mave"));

		assertThat(lastWhisperRequest).contains("name=\"file\"", "name=\"language\"", "auto",
				"name=\"response_format\"", "verbose_json");
	}

	private static void handleInference(HttpExchange exchange) throws IOException {
		lastWhisperRequest = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		respond(exchange, 200, "{\"text\":\"Hello Mave\",\"language\":\"english\",\"duration\":1.25}");
	}

	private static void respond(HttpExchange exchange, int status, String response) throws IOException {
		byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}

	private static byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' };
	}

}
