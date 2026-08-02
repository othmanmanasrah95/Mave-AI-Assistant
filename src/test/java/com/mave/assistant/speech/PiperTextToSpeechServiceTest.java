package com.mave.assistant.speech;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.TextToSpeechFailedException;
import com.mave.assistant.exception.TextToSpeechServiceUnavailableException;
import com.mave.assistant.exception.TextToSpeechTimeoutException;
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

class PiperTextToSpeechServiceTest {

	private HttpServer server;

	private AssistantProperties properties;

	private volatile String lastRequestBody;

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
	void validPiperWavResponseIsReturned() {
		this.server.createContext("/synthesize", exchange -> respond(exchange, 200, "audio/wav", wav()));

		SpeechSynthesisResult result = service().synthesize(new SpeechSynthesisRequest("Hello Mave", null, null));

		assertThat(result.audio()).startsWith(new byte[] { 'R', 'I', 'F', 'F' });
		assertThat(result.contentType()).isEqualTo("audio/wav");
		assertThat(result.voice()).isEqualTo("en_US-lessac-medium");
		assertThat(result.speed()).isEqualTo(1.0);
		assertThat(result.provider()).isEqualTo("piper");
		assertThat(result.processingTimeMs()).isGreaterThanOrEqualTo(0);
	}

	@Test
	void textVoiceAndMappedLengthScaleAreSent() {
		this.server.createContext("/synthesize", exchange -> {
			this.lastRequestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			respond(exchange, 200, "audio/wav", wav());
		});

		service().synthesize(new SpeechSynthesisRequest("Hello", "en_US-lessac-medium", 2.0));

		assertThat(this.lastRequestBody).contains("\"text\":\"Hello\"");
		assertThat(this.lastRequestBody).contains("\"voice\":\"en_US-lessac-medium\"");
		assertThat(this.lastRequestBody).contains("\"length_scale\":0.5");
	}

	@Test
	void connectionFailureBecomesServiceUnavailableException() {
		int port = this.server.getAddress().getPort();
		this.server.stop(0);
		this.properties.getSpeech().getPiper().setBaseUrl("http://127.0.0.1:" + port);

		assertThatThrownBy(() -> service().synthesize(new SpeechSynthesisRequest("Hello", null, null)))
			.isInstanceOf(TextToSpeechServiceUnavailableException.class);
	}

	@Test
	void timeoutBecomesTextToSpeechTimeoutException() {
		this.properties.getSpeech().setRequestTimeout(Duration.ofMillis(100));
		this.server.createContext("/synthesize", exchange -> {
			try {
				Thread.sleep(500);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			respond(exchange, 200, "audio/wav", wav());
		});

		assertThatThrownBy(() -> service().synthesize(new SpeechSynthesisRequest("Hello", null, null)))
			.isInstanceOf(TextToSpeechTimeoutException.class);
	}

	@Test
	void emptyResponseBecomesFailedException() {
		this.server.createContext("/synthesize", exchange -> respond(exchange, 200, "audio/wav", new byte[0]));

		assertThatThrownBy(() -> service().synthesize(new SpeechSynthesisRequest("Hello", null, null)))
			.isInstanceOf(TextToSpeechFailedException.class);
	}

	@Test
	void invalidWavSignatureBecomesFailedException() {
		this.server.createContext("/synthesize", exchange -> respond(exchange, 200, "audio/wav", "not-wav".getBytes()));

		assertThatThrownBy(() -> service().synthesize(new SpeechSynthesisRequest("Hello", null, null)))
			.isInstanceOf(TextToSpeechFailedException.class);
	}

	@Test
	void incorrectContentTypeBecomesFailedException() {
		this.server.createContext("/synthesize",
				exchange -> respond(exchange, 200, "application/json", "{\"error\":true}".getBytes()));

		assertThatThrownBy(() -> service().synthesize(new SpeechSynthesisRequest("Hello", null, null)))
			.isInstanceOf(TextToSpeechFailedException.class);
	}

	@Test
	void piperWavMislabelledAsTextHtmlIsAcceptedWhenSignatureIsValid() {
		this.server.createContext("/synthesize", exchange -> respond(exchange, 200, "text/html; charset=utf-8", wav()));

		SpeechSynthesisResult result = service().synthesize(new SpeechSynthesisRequest("Hello Mave", null, null));

		assertThat(result.audio()).startsWith(new byte[] { 'R', 'I', 'F', 'F' });
		assertThat(result.contentType()).isEqualTo("audio/wav");
	}

	@Test
	void healthReportsReachableServer() {
		this.server.createContext("/info", exchange -> respond(exchange, 200, "application/json", "{}".getBytes()));

		SpeechHealthResult result = service().health();

		assertThat(result.status()).isEqualTo("UP");
		assertThat(result.serverReachable()).isTrue();
		assertThat(result.defaultVoiceConfigured()).isTrue();
	}

	@Test
	void voicesIncludeConfiguredAndServerReportedVoices() {
		this.server.createContext("/voices",
				exchange -> respond(exchange, 200, "application/json",
						"{\"en_US-lessac-medium\":{\"language\":\"en_US\"}}".getBytes(StandardCharsets.UTF_8)));

		VoiceListResult result = service().voices();

		assertThat(result.voices()).anySatisfy(voice -> {
			assertThat(voice.id()).isEqualTo("en_US-lessac-medium");
			assertThat(voice.language()).isEqualTo("en_US");
			assertThat(voice.selected()).isTrue();
			assertThat(voice.available()).isTrue();
		});
	}

	private PiperTextToSpeechService service() {
		return new PiperTextToSpeechService(this.properties, new SpeechTextValidator(this.properties));
	}

	private byte[] wav() {
		return new byte[] { 'R', 'I', 'F', 'F', 36, 0, 0, 0, 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' };
	}

	private void respond(HttpExchange exchange, int status, String contentType, byte[] response) throws IOException {
		exchange.getResponseHeaders().add("Content-Type", contentType);
		exchange.sendResponseHeaders(status, response.length);
		exchange.getResponseBody().write(response);
		exchange.close();
	}

}
