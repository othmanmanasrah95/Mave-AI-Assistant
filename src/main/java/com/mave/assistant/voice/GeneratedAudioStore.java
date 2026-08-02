package com.mave.assistant.voice;

import java.util.Optional;

public interface GeneratedAudioStore {

	GeneratedAudio save(byte[] audio, String contentType, String voice);

	Optional<GeneratedAudio> find(String id);

	void delete(String id);

	int removeExpired();

}
