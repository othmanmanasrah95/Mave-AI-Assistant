package com.mave.assistant.tool.builtin;

import com.mave.assistant.config.AssistantProperties;
import com.mave.assistant.config.VoicePipelineProperties;
import com.mave.assistant.provider.AiProvider;
import com.mave.assistant.provider.AiProviderRouter;
import com.mave.assistant.speech.TextToSpeechService;
import com.mave.assistant.tool.AssistantTool;
import com.mave.assistant.tool.AssistantToolDefinition;
import com.mave.assistant.tool.ToolExecutionContext;
import com.mave.assistant.tool.ToolRisk;
import com.mave.assistant.transcription.SpeechToTextService;
import org.springframework.stereotype.Component;

@Component
public class MaveStatusTool implements AssistantTool<MaveStatusInput, MaveStatusResult> {

	private final AssistantProperties properties;

	private final VoicePipelineProperties voiceProperties;

	private final AiProviderRouter providerRouter;

	private final SpeechToTextService speechToTextService;

	private final TextToSpeechService textToSpeechService;

	public MaveStatusTool(AssistantProperties properties, VoicePipelineProperties voiceProperties,
			AiProviderRouter providerRouter, SpeechToTextService speechToTextService,
			TextToSpeechService textToSpeechService) {
		this.properties = properties;
		this.voiceProperties = voiceProperties;
		this.providerRouter = providerRouter;
		this.speechToTextService = speechToTextService;
		this.textToSpeechService = textToSpeechService;
	}

	@Override
	public AssistantToolDefinition definition() {
		return new AssistantToolDefinition("mave.status", "mave_status", "Mave service status",
				"Return summarized availability for Mave backend, selected AI provider, Whisper, Piper, and voice pipeline.",
				ToolRisk.READ_ONLY, this.properties.getTools().isEnabled(), false);
	}

	@Override
	public Class<MaveStatusInput> inputType() {
		return MaveStatusInput.class;
	}

	@Override
	public MaveStatusResult execute(MaveStatusInput input, ToolExecutionContext context) {
		String selectedProvider = this.providerRouter.selectedProviderName();
		boolean aiAvailable = this.providerRouter.providers()
			.stream()
			.filter(provider -> provider.getName().equals(selectedProvider))
			.findFirst()
			.map(AiProvider::isAvailable)
			.orElse(false);
		boolean whisperAvailable = safeWhisperAvailable();
		boolean piperAvailable = safePiperAvailable();
		boolean voiceAvailable = this.voiceProperties.isEnabled() && whisperAvailable && piperAvailable && aiAvailable;
		return new MaveStatusResult("UP", new MaveStatusResult.StageStatus(selectedProvider, aiAvailable),
				new MaveStatusResult.StageStatus(this.properties.getTranscription().getProvider(), whisperAvailable),
				new MaveStatusResult.StageStatus(this.properties.getSpeech().getProvider(), piperAvailable),
				new MaveStatusResult.StageStatus("combined", voiceAvailable));
	}

	private boolean safeWhisperAvailable() {
		try {
			return this.speechToTextService.health().serverReachable();
		}
		catch (Exception ex) {
			return false;
		}
	}

	private boolean safePiperAvailable() {
		try {
			return this.textToSpeechService.health().serverReachable();
		}
		catch (Exception ex) {
			return false;
		}
	}

}
