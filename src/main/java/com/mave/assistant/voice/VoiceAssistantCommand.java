package com.mave.assistant.voice;

import org.springframework.web.multipart.MultipartFile;

public record VoiceAssistantCommand(MultipartFile audio, String language, String conversationId, String voice,
		Double speed) {
}
