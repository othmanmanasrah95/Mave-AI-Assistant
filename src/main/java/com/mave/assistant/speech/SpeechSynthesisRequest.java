package com.mave.assistant.speech;

public record SpeechSynthesisRequest(String text, String voice, Double speed) {
}
