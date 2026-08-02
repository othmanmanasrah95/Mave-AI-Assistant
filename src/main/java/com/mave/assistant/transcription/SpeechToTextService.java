package com.mave.assistant.transcription;

import org.springframework.web.multipart.MultipartFile;

public interface SpeechToTextService {

	TranscriptionResult transcribe(MultipartFile audioFile, String requestedLanguage);

	TranscriptionHealthResult health();

}
