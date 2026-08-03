package com.mave.assistant.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.mave.assistant.assistant.AssistantService;
import com.mave.assistant.provider.AiProvider;
import com.mave.assistant.provider.AiProviderRequest;
import com.mave.assistant.provider.AiProviderResponse;
import com.mave.assistant.provider.AiProviderRouter;
import com.mave.assistant.speech.SpeechHealthResult;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.transcription.SpeechToTextService;
import com.mave.assistant.transcription.TranscriptionHealthResult;
import com.mave.assistant.voice.GeneratedAudioStore;
import com.mave.assistant.voice.VoiceAssistantService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "assistant.ai.provider=ollama", "spring.ai.model.chat=ollama",
				"spring.ai.anthropic.api-key=" })
class StaticInterfaceControllerTest {

	private final HttpClient httpClient = HttpClient.newHttpClient();

	@Value("${local.server.port}")
	private int port;

	@MockitoBean
	private AssistantService assistantService;

	@MockitoBean
	private VoiceAssistantService voiceAssistantService;

	@MockitoBean
	private SpeechToTextService speechToTextService;

	@MockitoBean
	private TextToSpeechService textToSpeechService;

	@MockitoBean
	private AiProviderRouter aiProviderRouter;

	@MockitoBean
	private GeneratedAudioStore generatedAudioStore;

	@Test
	void rootServesPushToTalkInterface() throws Exception {
		HttpResponse<String> response = get("/");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().firstValue("content-type")).hasValueSatisfying(value -> assertThat(value)
			.contains("text/html"));
		assertThat(response.body()).contains("Mave", "Push-to-talk", "/js/mave.js", "/favicon.svg");
		assertThat(response.headers().firstValue("x-content-type-options")).contains("nosniff");
		assertThat(response.headers().firstValue("permissions-policy")).contains("microphone=(self)");
	}

	@Test
	void mainJavaScriptResourceIsAvailable() throws Exception {
		HttpResponse<String> response = get("/js/mave.js");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().firstValue("content-type")).hasValueSatisfying(value -> assertThat(value)
			.contains("javascript"));
		assertThat(response.body())
			.contains("navigator.mediaDevices.getUserMedia", "AudioContext", "WAV_MIME_TYPE = \"audio/wav\"",
					"writeAscii(view, 0, \"RIFF\")", "mave-recording.${extension}")
			.doesNotContain("MediaRecorder", "audio/webm;codecs=opus")
			.doesNotContain("ANTHROPIC_API_KEY");
	}

	@Test
	void faviconResourceIsAvailable() throws Exception {
		HttpResponse<String> response = get("/favicon.svg");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().firstValue("content-type")).hasValueSatisfying(value -> assertThat(value)
			.contains("image/svg"));
		assertThat(response.body()).contains("<svg", "<path");
	}

	@Test
	void mainCssResourceIsAvailable() throws Exception {
		HttpResponse<String> response = get("/css/mave.css");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().firstValue("content-type")).hasValueSatisfying(value -> assertThat(value)
			.contains("text/css"));
		assertThat(response.body()).contains("prefers-reduced-motion");
	}

	@Test
	void privateFilesAreNotExposedAsStaticResources() throws Exception {
		assertThat(get("/.env").statusCode()).isEqualTo(404);
		assertThat(get("/application.yaml").statusCode()).isEqualTo(404);
	}

	@Test
	void existingApiRoutesAreNotShadowedByStaticInterface() throws Exception {
		when(this.speechToTextService.health())
			.thenReturn(new TranscriptionHealthResult("UP", "Mave", "whisper-cpp", true, "http://127.0.0.1:8081",
					Instant.now()));
		when(this.textToSpeechService.health())
			.thenReturn(new SpeechHealthResult("UP", "Mave", "piper", true, true, Instant.now()));
		when(this.aiProviderRouter.selectedProviderName()).thenReturn("ollama");
		when(this.aiProviderRouter.providers()).thenReturn(List.of(availableOllamaProvider()));

		HttpResponse<String> response = get("/api/assistant/voice/health");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("\"ready\":true");
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + this.port + path)).GET().build();
		return this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private AiProvider availableOllamaProvider() {
		return new AiProvider() {
			@Override
			public String getName() {
				return "ollama";
			}

			@Override
			public String getModelName() {
				return "qwen3:4b";
			}

			@Override
			public boolean isAvailable() {
				return true;
			}

			@Override
			public AiProviderResponse generate(AiProviderRequest request) {
				throw new UnsupportedOperationException("Static interface tests do not generate AI responses.");
			}
		};
	}

}
