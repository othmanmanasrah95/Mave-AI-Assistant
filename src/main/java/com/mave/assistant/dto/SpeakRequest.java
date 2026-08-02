package com.mave.assistant.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = false)
public record SpeakRequest(String text, String voice, Double speed) {
}
