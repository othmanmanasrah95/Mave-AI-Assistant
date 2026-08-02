package com.mave.assistant.provider;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.exception.ProviderUnavailableException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OllamaAiProvider implements AiProvider {

	static final String NAME = "ollama";

	private static final Duration AVAILABILITY_TIMEOUT = Duration.ofSeconds(2);

	private final ObjectProvider<OllamaChatModel> chatModel;

	private final AssistantProperties properties;

	private final String modelName;

	private final String baseUrl;

	private final HttpClient httpClient;

	public OllamaAiProvider(ObjectProvider<OllamaChatModel> chatModel, AssistantProperties properties,
			@Value("${spring.ai.ollama.chat.model}") String modelName,
			@Value("${spring.ai.ollama.base-url}") String baseUrl) {
		this.chatModel = chatModel;
		this.properties = properties;
		this.modelName = modelName;
		this.baseUrl = baseUrl;
		this.httpClient = HttpClient.newBuilder().connectTimeout(AVAILABILITY_TIMEOUT).build();
	}

	@Override
	public String getName() {
		return NAME;
	}

	@Override
	public String getModelName() {
		return this.modelName;
	}

	@Override
	public boolean isAvailable() {
		try {
			HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create(this.baseUrl + "/api/tags"))
				.timeout(AVAILABILITY_TIMEOUT)
				.GET()
				.build();
			int status = this.httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
			return status >= 200 && status < 300;
		}
		catch (Exception ex) {
			return false;
		}
	}

	@Override
	public AiProviderResponse generate(AiProviderRequest request) {
		OllamaChatModel model = this.chatModel.getIfAvailable();
		if (model == null) {
			throw new ProviderUnavailableException("The selected Ollama provider is not configured.");
		}
		return ProviderSupport.generateWithTimeout(this, model, request, this.properties);
	}

}
