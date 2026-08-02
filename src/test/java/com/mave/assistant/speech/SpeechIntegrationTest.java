package com.mave.assistant.speech;

import static org.assertj.core.api.Assertions.assertThat;

import com.mave.assistant.config.AssistantProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SpeechIntegrationTest {

	private HttpServer server;

	private AssistantProperties properties;

	@BeforeEach
	void setUp() throws IOException {
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.setExecutor(Executors.newSingleThreadExecutor());
		this.server.start();

		this.properties = new AssistantProperties();
		this.properties.getSpeech().getPiper().setBaseUrl("http://127.0.0.1:" + this.server.getAddress().getPort());
		this.properties.getSpeech().setRequestTimeout(Duration.ofSeconds(2));
		this.properties.getSpeech().getPiper().setDefaultVoice("en_US-lessac-medium");
		this.properties.getSpeech().getPiper().setAllowedVoices(java.util.List.of("en_US-lessac-medium"));
	}

	@AfterEach
	void tearDown() {
		if (this.server != null) {
			this.server.stop(0);
		}
	}

	@Test
	void completeControllerServiceAdapterFlowReturnsWav() throws Exception {
		this.server.createContext("/synthesize", exchange -> respond(exchange, 200, "audio/wav", wav()));
		PiperTextToSpeechService service = new PiperTextToSpeechService(this.properties,
				new SpeechTextValidator(this.properties));

		SpeechSynthesisResult result = service.synthesize(new SpeechSynthesisRequest("Hello Mave", null, 1.0));

		assertThat(result.audio()).startsWith(new byte[] { 'R', 'I', 'F', 'F' });
		assertThat(result.voice()).isEqualTo("en_US-lessac-medium");
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' };
	}

	private void respond(HttpExchange exchange, int status, String contentType, byte[] response) throws IOException {
		byte[] requestBody = exchange.getRequestBody().readAllBytes();
		assertThat(new String(requestBody, StandardCharsets.UTF_8)).contains("Hello Mave");
		exchange.getResponseHeaders().add("Content-Type", contentType);
		exchange.sendResponseHeaders(status, response.length);
		exchange.getResponseBody().write(response);
		exchange.close();
	}

}
