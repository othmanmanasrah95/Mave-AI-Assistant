package com.mave.assistant.speech;

public interface TextToSpeechService {

	SpeechSynthesisResult synthesize(SpeechSynthesisRequest request);

	SpeechHealthResult health();

	VoiceListResult voices();

}
