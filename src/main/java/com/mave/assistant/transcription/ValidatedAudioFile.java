package com.mave.assistant.transcription;

public record ValidatedAudioFile(String safeFilename, String extension, String contentType, byte[] content) {
}
