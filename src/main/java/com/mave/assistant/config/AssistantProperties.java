package com.mave.assistant.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.util.unit.DataSize;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "assistant")
public class AssistantProperties {

	@NotBlank
	private String name = "Mave";

	@NotBlank
	private String systemPrompt = """
			You are Mave, a helpful, concise, and reliable personal AI assistant.
			Clearly say when you do not know something.
			Never claim that an action was completed unless the application actually completed it.
			""";

	@Valid
	private Ai ai = new Ai();

	@Valid
	private Conversation conversation = new Conversation();

	@Valid
	private Transcription transcription = new Transcription();

	@Valid
	private Speech speech = new Speech();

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

	public Transcription getTranscription() {
		return this.transcription;
	}

	public void setTranscription(Transcription transcription) {
		this.transcription = transcription;
	}

	public Speech getSpeech() {
		return this.speech;
	}

	public void setSpeech(Speech speech) {
		this.speech = speech;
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

	public static class Transcription {

		@NotBlank
		private String provider = "whisper-cpp";

		@NotNull
		private DataSize maxFileSize = DataSize.ofMegabytes(25);

		@NotNull
		private Duration connectTimeout = Duration.ofSeconds(5);

		@NotNull
		private Duration requestTimeout = Duration.ofSeconds(120);

		@NotEmpty
		private List<String> allowedExtensions = new ArrayList<>(
				List.of("wav", "mp3", "m4a", "flac", "ogg", "webm"));

		@NotEmpty
		private List<String> allowedMimeTypes = new ArrayList<>(List.of("audio/wav", "audio/x-wav", "audio/wave",
				"audio/mpeg", "audio/mp3", "audio/mp4", "audio/x-m4a", "audio/flac", "audio/x-flac", "audio/ogg",
				"audio/webm", "application/octet-stream"));

		@NotEmpty
		private List<String> allowedLanguages = new ArrayList<>(List.of("auto", "en", "ar"));

		@Valid
		private Whisper whisper = new Whisper();

		public String getProvider() {
			return this.provider;
		}

		public void setProvider(String provider) {
			this.provider = provider;
		}

		public DataSize getMaxFileSize() {
			return this.maxFileSize;
		}

		public void setMaxFileSize(DataSize maxFileSize) {
			this.maxFileSize = maxFileSize;
		}

		public Duration getConnectTimeout() {
			return this.connectTimeout;
		}

		public void setConnectTimeout(Duration connectTimeout) {
			this.connectTimeout = connectTimeout;
		}

		public Duration getRequestTimeout() {
			return this.requestTimeout;
		}

		public void setRequestTimeout(Duration requestTimeout) {
			this.requestTimeout = requestTimeout;
		}

		public List<String> getAllowedExtensions() {
			return this.allowedExtensions;
		}

		public void setAllowedExtensions(List<String> allowedExtensions) {
			this.allowedExtensions = allowedExtensions;
		}

		public List<String> getAllowedMimeTypes() {
			return this.allowedMimeTypes;
		}

		public void setAllowedMimeTypes(List<String> allowedMimeTypes) {
			this.allowedMimeTypes = allowedMimeTypes;
		}

		public List<String> getAllowedLanguages() {
			return this.allowedLanguages;
		}

		public void setAllowedLanguages(List<String> allowedLanguages) {
			this.allowedLanguages = allowedLanguages;
		}

		public Whisper getWhisper() {
			return this.whisper;
		}

		public void setWhisper(Whisper whisper) {
			this.whisper = whisper;
		}

	}

	public static class Whisper {

		@NotBlank
		private String baseUrl = "http://127.0.0.1:8081";

		@NotBlank
		private String transcriptionPath = "/inference";

		@NotBlank
		private String healthPath = "/health";

		@NotBlank
		private String defaultLanguage = "auto";

		public String getBaseUrl() {
			return this.baseUrl;
		}

		public void setBaseUrl(String baseUrl) {
			this.baseUrl = baseUrl;
		}

		public String getTranscriptionPath() {
			return this.transcriptionPath;
		}

		public void setTranscriptionPath(String transcriptionPath) {
			this.transcriptionPath = transcriptionPath;
		}

		public String getHealthPath() {
			return this.healthPath;
		}

		public void setHealthPath(String healthPath) {
			this.healthPath = healthPath;
		}

		public String getDefaultLanguage() {
			return this.defaultLanguage;
		}

		public void setDefaultLanguage(String defaultLanguage) {
			this.defaultLanguage = defaultLanguage;
		}

	}

	public static class Speech {

		@NotBlank
		private String provider = "piper";

		@Min(1)
		private int maxTextLength = 5000;

		@NotNull
		private Duration connectTimeout = Duration.ofSeconds(5);

		@NotNull
		private Duration requestTimeout = Duration.ofSeconds(60);

		@DecimalMin("0.5")
		@DecimalMax("2.0")
		private double minSpeed = 0.5;

		@DecimalMin("0.5")
		@DecimalMax("2.0")
		private double maxSpeed = 2.0;

		@Valid
		private Piper piper = new Piper();

		public String getProvider() {
			return this.provider;
		}

		public void setProvider(String provider) {
			this.provider = provider;
		}

		public int getMaxTextLength() {
			return this.maxTextLength;
		}

		public void setMaxTextLength(int maxTextLength) {
			this.maxTextLength = maxTextLength;
		}

		public Duration getConnectTimeout() {
			return this.connectTimeout;
		}

		public void setConnectTimeout(Duration connectTimeout) {
			this.connectTimeout = connectTimeout;
		}

		public Duration getRequestTimeout() {
			return this.requestTimeout;
		}

		public void setRequestTimeout(Duration requestTimeout) {
			this.requestTimeout = requestTimeout;
		}

		public double getMinSpeed() {
			return this.minSpeed;
		}

		public void setMinSpeed(double minSpeed) {
			this.minSpeed = minSpeed;
		}

		public double getMaxSpeed() {
			return this.maxSpeed;
		}

		public void setMaxSpeed(double maxSpeed) {
			this.maxSpeed = maxSpeed;
		}

		public Piper getPiper() {
			return this.piper;
		}

		public void setPiper(Piper piper) {
			this.piper = piper;
		}

	}

	public static class Piper {

		@NotBlank
		private String baseUrl = "http://127.0.0.1:8082";

		@NotBlank
		private String synthesisPath = "/synthesize";

		@NotBlank
		private String healthPath = "/info";

		@NotBlank
		private String voicesPath = "/voices";

		private String defaultVoice = "";

		@NotBlank
		private String outputFormat = "wav";

		@DecimalMin("0.5")
		@DecimalMax("2.0")
		private double defaultSpeed = 1.0;

		private List<String> allowedVoices = new ArrayList<>();

		public String getBaseUrl() {
			return this.baseUrl;
		}

		public void setBaseUrl(String baseUrl) {
			this.baseUrl = baseUrl;
		}

		public String getSynthesisPath() {
			return this.synthesisPath;
		}

		public void setSynthesisPath(String synthesisPath) {
			this.synthesisPath = synthesisPath;
		}

		public String getHealthPath() {
			return this.healthPath;
		}

		public void setHealthPath(String healthPath) {
			this.healthPath = healthPath;
		}

		public String getVoicesPath() {
			return this.voicesPath;
		}

		public void setVoicesPath(String voicesPath) {
			this.voicesPath = voicesPath;
		}

		public String getDefaultVoice() {
			return this.defaultVoice;
		}

		public void setDefaultVoice(String defaultVoice) {
			this.defaultVoice = defaultVoice;
		}

		public String getOutputFormat() {
			return this.outputFormat;
		}

		public void setOutputFormat(String outputFormat) {
			this.outputFormat = outputFormat;
		}

		public double getDefaultSpeed() {
			return this.defaultSpeed;
		}

		public void setDefaultSpeed(double defaultSpeed) {
			this.defaultSpeed = defaultSpeed;
		}

		public List<String> getAllowedVoices() {
			return this.allowedVoices;
		}

		public void setAllowedVoices(List<String> allowedVoices) {
			this.allowedVoices = allowedVoices;
		}

	}

}
