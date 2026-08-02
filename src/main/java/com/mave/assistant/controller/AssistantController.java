package com.mave.assistant.controller;

import com.mave.assistant.assistant.AssistantService;
import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.dto.AssistantHealthResponse;
import com.mave.assistant.dto.AssistantRequest;
import com.mave.assistant.dto.AssistantResponse;
import com.mave.assistant.dto.ProviderInfoResponse;
import com.mave.assistant.dto.ProvidersResponse;
import com.mave.assistant.provider.AiProvider;
import com.mave.assistant.provider.AiProviderRouter;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

	private final AssistantService assistantService;

	private final AiProviderRouter providerRouter;

	private final AssistantProperties properties;

	public AssistantController(AssistantService assistantService, AiProviderRouter providerRouter,
			AssistantProperties properties) {
		this.assistantService = assistantService;
		this.providerRouter = providerRouter;
		this.properties = properties;
	}

	@PostMapping("/chat")
	public ResponseEntity<AssistantResponse> chat(@Valid @RequestBody AssistantRequest request) {
		return ResponseEntity.ok(this.assistantService.chat(request));
	}

	@GetMapping("/providers")
	public ProvidersResponse providers() {
		String selectedProvider = this.providerRouter.selectedProviderName();
		List<ProviderInfoResponse> providers = this.providerRouter.providers()
			.stream()
			.map(provider -> new ProviderInfoResponse(provider.getName(), provider.getModelName(),
					provider.getName().equals(selectedProvider), provider.isAvailable()))
			.toList();
		return new ProvidersResponse(selectedProvider, providers);
	}

	@GetMapping("/health")
	public AssistantHealthResponse health() {
		String selectedProvider = this.providerRouter.selectedProviderName();
		boolean providerAvailable = this.providerRouter.providers()
			.stream()
			.filter(provider -> provider.getName().equals(selectedProvider))
			.findFirst()
			.map(AiProvider::isAvailable)
			.orElse(false);
		return new AssistantHealthResponse("UP", this.properties.getName(), selectedProvider, providerAvailable,
				Instant.now());
	}

}
