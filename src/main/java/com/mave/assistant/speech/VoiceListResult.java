package com.mave.assistant.speech;

import java.time.Instant;
import java.util.List;

public record VoiceListResult(String provider, String defaultVoice, List<VoiceInfo> voices, Instant timestamp) {
}
