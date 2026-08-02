package com.mave.assistant.transcription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.TranscriptionFailedException;
import com.mave.assistant.exception.TranscriptionServiceUnavailableException;
import com.mave.assistant.exception.TranscriptionTimeoutException;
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
import org.springframework.mock.web.MockMultipartFile;

class WhisperCppSpeechToTextServiceTest {

	private HttpServer server;

	private AssistantProperties properties;

	private volatile String lastRequestBody;

	@BeforeEach
	void setUp() throws IOException {
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.setExecutor(Executors.newSingleThreadExecutor());
		this.server.start();

		this.properties = new AssistantProperties();
		this.properties.getTranscription()
			.getWhisper()
			.setBaseUrl("http://127.0.0.1:" + this.server.getAddress().getPort());
		this.properties.getTranscription().setRequestTimeout(Duration.ofSeconds(2));
	}

	@AfterEach
	void tearDown() {
		if (this.server != null) {
			this.server.stop(0);
		}
	}

	@Test
	void validWhisperResponseIsNormalized() {
		this.server.createContext("/inference", exchange -> respond(exchange, 200,
				"{\"text\":\" Hello Mave \",\"language\":\"english\",\"duration\":2.435}"));

		TranscriptionResult result = service().transcribe(wavFile(), "auto");

		assertThat(result.transcript()).isEqualTo("Hello Mave");
		assertThat(result.detectedLanguage()).isEqualTo("en");
		assertThat(result.requestedLanguage()).isEqualTo("auto");
		assertThat(result.durationMs()).isEqualTo(2435);
		assertThat(result.provider()).isEqualTo("whisper-cpp");
		assertThat(result.assistant()).isEqualTo("Mave");
		assertThat(result.processingTimeMs()).isGreaterThanOrEqualTo(0);
	}

	@Test
	void requestedLanguageIsForwarded() {
		this.server.createContext("/inference", exchange -> {
			this.lastRequestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			respond(exchange, 200, "{\"text\":\"مرحبا\",\"language\":\"arabic\"}");
		});

		service().transcribe(wavFile(), "ar");

		assertThat(this.lastRequestBody).contains("name=\"language\"", "ar");
	}

	@Test
	void defaultLanguageIsUsedWhenAbsent() {
		this.properties.getTranscription().getWhisper().setDefaultLanguage("en");
		this.server.createContext("/inference", exchange -> {
			this.lastRequestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			respond(exchange, 200, "{\"text\":\"hello\",\"language\":\"english\"}");
		});

		service().transcribe(wavFile(), null);

		assertThat(this.lastRequestBody).contains("name=\"language\"", "en");
	}

	@Test
	void timeoutBecomesTranscriptionTimeoutException() {
		this.properties.getTranscription().setRequestTimeout(Duration.ofMillis(100));
		this.server.createContext("/inference", exchange -> {
			try {
				Thread.sleep(500);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			respond(exchange, 200, "{\"text\":\"late\"}");
		});

		assertThatThrownBy(() -> service().transcribe(wavFile(), "en"))
			.isInstanceOf(TranscriptionTimeoutException.class);
	}

	@Test
	void invalidUpstreamResponseBecomesTranscriptionFailedException() {
		this.server.createContext("/inference", exchange -> respond(exchange, 200, "not-json"));

		assertThatThrownBy(() -> service().transcribe(wavFile(), "en"))
			.isInstanceOf(TranscriptionFailedException.class);
	}

	@Test
	void connectionFailureBecomesServiceUnavailableException() {
		int port = this.server.getAddress().getPort();
		this.server.stop(0);
		this.properties.getTranscription().getWhisper().setBaseUrl("http://127.0.0.1:" + port);

		assertThatThrownBy(() -> service().transcribe(wavFile(), "en"))
			.isInstanceOf(TranscriptionServiceUnavailableException.class);
	}

	@Test
	void healthReportsReachableServer() {
		this.server.createContext("/health", exchange -> respond(exchange, 200, "{\"status\":\"ok\"}"));

		TranscriptionHealthResult result = service().health();

		assertThat(result.status()).isEqualTo("UP");
		assertThat(result.serverReachable()).isTrue();
	}

	private WhisperCppSpeechToTextService service() {
		return new WhisperCppSpeechToTextService(this.properties, new AudioFileValidator(this.properties));
	}

	private MockMultipartFile wavFile() {
		return new MockMultipartFile("audio", "sample.wav", "audio/wav", wav());
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' };
	}

	private void respond(HttpExchange exchange, int status, String response) throws IOException {
		byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}

}
