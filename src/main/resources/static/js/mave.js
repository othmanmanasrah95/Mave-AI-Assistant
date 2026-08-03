(function () {
	"use strict";

	const MIN_RECORDING_MS = 300;
	const MAX_RECORDING_MS = 60_000;
	const SESSION_KEY = "mave.conversationId";

	const state = {
		phase: "idle",
		mediaStream: null,
		audioContext: null,
		audioSource: null,
		audioProcessor: null,
		silentGain: null,
		audioBuffers: [],
		audioSampleRate: null,
		submitAfterStop: false,
		recordingStartedAt: null,
		recordingTimerId: null,
		maxRecordingTimerId: null,
		conversationId: readConversationId(),
		activeRequestController: null,
		currentAudio: null,
		latestAudioUrl: null,
		latestAudioObjectUrl: null,
		latestAudioExpiredAt: null,
		latestAudioMimeType: null,
		voiceHealth: null,
		isPointerRecording: false,
		isKeyboardRecording: false,
		activePointerId: null,
		pendingStopAction: null
	};

	const els = {
		health: document.querySelector(".health"),
		healthLabel: document.getElementById("health-label"),
		retryHealthButton: document.getElementById("retry-health-button"),
		talkButton: document.getElementById("talk-button"),
		talkButtonLabel: document.getElementById("talk-button-label"),
		timer: document.getElementById("recording-timer"),
		status: document.getElementById("status-text"),
		error: document.getElementById("error-panel"),
		transcript: document.getElementById("transcript-text"),
		response: document.getElementById("response-text"),
		metadata: document.getElementById("metadata-text"),
		pendingActionPanel: document.getElementById("pending-action-panel"),
		replayButton: document.getElementById("replay-button"),
		stopButton: document.getElementById("stop-button"),
		audio: document.getElementById("response-audio"),
		textForm: document.getElementById("text-form"),
		textInput: document.getElementById("text-input"),
		sendTextButton: document.getElementById("send-text-button"),
		clearButton: document.getElementById("clear-button"),
		cancelButton: document.getElementById("cancel-button"),
		conversationStatus: document.getElementById("conversation-status")
	};

	document.addEventListener("DOMContentLoaded", init);

	function init() {
		state.currentAudio = els.audio;
		bindEvents();
		updateUi("Ready when you are.");
		if (!supportsRecording()) {
			setPhase("disabled", "This browser does not support microphone recording. Use the text input instead.");
			showError("This browser does not support microphone recording. Use the text input instead.");
		}
		checkVoiceHealth();
	}

	function bindEvents() {
		els.retryHealthButton.addEventListener("click", checkVoiceHealth);
		els.talkButton.addEventListener("pointerdown", onPointerDown);
		els.talkButton.addEventListener("pointerup", onPointerUp);
		els.talkButton.addEventListener("pointercancel", onPointerCancel);
		document.addEventListener("pointerup", onPointerUp);
		document.addEventListener("pointercancel", onPointerCancel);
		els.talkButton.addEventListener("contextmenu", (event) => event.preventDefault());
		els.talkButton.addEventListener("keydown", onTalkKeyDown);
		els.talkButton.addEventListener("keyup", onTalkKeyUp);
		els.textForm.addEventListener("submit", submitText);
		els.replayButton.addEventListener("click", replayResponse);
		els.stopButton.addEventListener("click", stopPlayback);
		els.clearButton.addEventListener("click", clearConversation);
		els.cancelButton.addEventListener("click", cancelActiveRequest);
		els.audio.addEventListener("ended", () => setPhase("idle", "Response playback finished."));
		els.audio.addEventListener("pause", updatePlaybackButtons);
		els.audio.addEventListener("play", updatePlaybackButtons);
		window.addEventListener("beforeunload", cleanupAll);
	}

	function supportsRecording() {
		return Boolean(window.isSecureContext && navigator.mediaDevices && navigator.mediaDevices.getUserMedia && (window.AudioContext || window.webkitAudioContext));
	}

	async function onPointerDown(event) {
		if (event.button !== undefined && event.button !== 0) {
			return;
		}
		event.preventDefault();
		if (state.phase === "recording") {
			return;
		}
		state.isPointerRecording = true;
		state.activePointerId = event.pointerId;
		state.pendingStopAction = null;
		try {
			els.talkButton.setPointerCapture(event.pointerId);
		}
		catch {
			// Pointer capture is best-effort.
		}
		await startRecording();
	}

	function onPointerUp(event) {
		if (state.activePointerId !== null && event.pointerId !== state.activePointerId) {
			return;
		}
		if (!state.isPointerRecording) {
			return;
		}
		event.preventDefault();
		state.isPointerRecording = false;
		state.activePointerId = null;
		if (state.phase === "requesting_permission") {
			state.pendingStopAction = "submit";
			setPhase("requesting_permission", "Microphone is opening. Your release was captured.");
			return;
		}
		stopRecordingAndSubmit();
	}

	function onPointerCancel(event) {
		if (event && state.activePointerId !== null && event.pointerId !== state.activePointerId) {
			return;
		}
		if (!state.isPointerRecording) {
			return;
		}
		state.isPointerRecording = false;
		state.activePointerId = null;
		if (state.phase === "requesting_permission") {
			state.pendingStopAction = "cancel";
			setPhase("requesting_permission", "Microphone request cancelled.");
			return;
		}
		stopRecordingWithoutSubmit("Recording cancelled.");
	}

	async function onTalkKeyDown(event) {
		if (event.key !== " " && event.key !== "Enter") {
			return;
		}
		event.preventDefault();
		if (event.repeat || state.isKeyboardRecording || state.phase === "recording") {
			return;
		}
		state.isKeyboardRecording = true;
		state.pendingStopAction = null;
		await startRecording();
	}

	function onTalkKeyUp(event) {
		if (event.key !== " " && event.key !== "Enter") {
			return;
		}
		event.preventDefault();
		if (!state.isKeyboardRecording) {
			return;
		}
		state.isKeyboardRecording = false;
		if (state.phase === "requesting_permission") {
			state.pendingStopAction = "submit";
			setPhase("requesting_permission", "Microphone is opening. Your release was captured.");
			return;
		}
		stopRecordingAndSubmit();
	}

	async function startRecording() {
		if (!supportsRecording()) {
			showError("Microphone recording is unavailable in this browser or context. Use HTTPS, localhost, or the text input.");
			return;
		}
		if (state.activeRequestController || ["recording", "requesting_permission", "uploading", "processing"].includes(state.phase)) {
			return;
		}
		clearError();
		stopPlayback();
		state.pendingStopAction = null;
		setPhase("requesting_permission", "Microphone permission required.");
		try {
			const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
			state.mediaStream = stream;
			startWavCapture(stream);
			state.recordingStartedAt = Date.now();
			setPhase("recording", "Listening... release to send.");
			startRecordingTimer();
			state.maxRecordingTimerId = window.setTimeout(() => {
				showError("Maximum recording length reached. Sending the recording now.");
				stopRecordingAndSubmit();
			}, MAX_RECORDING_MS);
			if (state.pendingStopAction === "cancel") {
				state.pendingStopAction = null;
				stopRecordingWithoutSubmit("Recording cancelled.");
			}
			else if (state.pendingStopAction === "submit") {
				state.pendingStopAction = null;
				window.setTimeout(stopRecordingAndSubmit, MIN_RECORDING_MS);
			}
		}
		catch (error) {
			state.pendingStopAction = null;
			cleanupMediaStream();
			setPhase("idle", "Microphone is unavailable.");
			showError(microphoneErrorMessage(error));
		}
	}

	function stopRecordingAndSubmit() {
		if (state.phase !== "recording" || !state.audioContext) {
			return;
		}
		state.submitAfterStop = true;
		stopRecordingTimer();
		setPhase("uploading", "Sending audio...");
		finishWavRecording();
	}

	function stopRecordingWithoutSubmit(message) {
		if (state.audioContext && state.phase === "recording") {
			state.submitAfterStop = false;
			finishWavRecording();
		}
		stopRecordingTimer();
		state.pendingStopAction = null;
		cleanupMediaStream();
		setPhase("idle", message);
	}

	function finishWavRecording() {
		const shouldSubmit = state.submitAfterStop;
		const durationMs = state.recordingStartedAt ? Date.now() - state.recordingStartedAt : 0;
		const buffers = state.audioBuffers.slice();
		const sampleRate = state.audioSampleRate || 16000;
		cleanupMediaStream();
		stopRecordingTimer();
		if (!shouldSubmit) {
			return;
		}
		if (durationMs < MIN_RECORDING_MS) {
			setPhase("idle", "Hold a little longer before releasing.");
			showError("Recording was too short. Hold the button for at least 300 ms.");
			return;
		}
		const blob = encodeWav(buffers, sampleRate);
		if (!blob.size) {
			setPhase("idle", "No audio was captured.");
			showError("No audio was captured. Check your microphone and try again.");
			return;
		}
		submitVoice(blob, "wav");
	}

	function startWavCapture(stream) {
		const AudioContextType = window.AudioContext || window.webkitAudioContext;
		const audioContext = new AudioContextType();
		const source = audioContext.createMediaStreamSource(stream);
		const processor = audioContext.createScriptProcessor(4096, 1, 1);
		const silentGain = audioContext.createGain();
		silentGain.gain.value = 0;
		state.audioContext = audioContext;
		state.audioSource = source;
		state.audioProcessor = processor;
		state.silentGain = silentGain;
		state.audioBuffers = [];
		state.audioSampleRate = audioContext.sampleRate;
		state.submitAfterStop = false;
		processor.onaudioprocess = (event) => {
			if (state.phase !== "recording" && state.phase !== "requesting_permission") {
				return;
			}
			const input = event.inputBuffer.getChannelData(0);
			state.audioBuffers.push(new Float32Array(input));
		};
		source.connect(processor);
		processor.connect(silentGain);
		silentGain.connect(audioContext.destination);
	}

	function encodeWav(buffers, sampleRate) {
		const samples = mergeAudioBuffers(buffers);
		const bytesPerSample = 2;
		const dataSize = samples.length * bytesPerSample;
		const buffer = new ArrayBuffer(44 + dataSize);
		const view = new DataView(buffer);
		writeAscii(view, 0, "RIFF");
		view.setUint32(4, 36 + dataSize, true);
		writeAscii(view, 8, "WAVE");
		writeAscii(view, 12, "fmt ");
		view.setUint32(16, 16, true);
		view.setUint16(20, 1, true);
		view.setUint16(22, 1, true);
		view.setUint32(24, sampleRate, true);
		view.setUint32(28, sampleRate * bytesPerSample, true);
		view.setUint16(32, bytesPerSample, true);
		view.setUint16(34, 16, true);
		writeAscii(view, 36, "data");
		view.setUint32(40, dataSize, true);
		let offset = 44;
		for (const sample of samples) {
			const clamped = Math.max(-1, Math.min(1, sample));
			view.setInt16(offset, clamped < 0 ? clamped * 0x8000 : clamped * 0x7fff, true);
			offset += 2;
		}
		return new Blob([view], { type: "audio/wav" });
	}

	function mergeAudioBuffers(buffers) {
		const length = buffers.reduce((total, buffer) => total + buffer.length, 0);
		const result = new Float32Array(length);
		let offset = 0;
		for (const buffer of buffers) {
			result.set(buffer, offset);
			offset += buffer.length;
		}
		return result;
	}

	function writeAscii(view, offset, value) {
		for (let i = 0; i < value.length; i++) {
			view.setUint8(offset + i, value.charCodeAt(i));
		}
	}

	async function submitVoice(audioBlob, extension) {
		const controller = beginRequest("processing", "Mave is processing your voice request...");
		const formData = new FormData();
		formData.append("audio", audioBlob, `mave-recording.${extension}`);
		if (state.conversationId) {
			formData.append("conversationId", state.conversationId);
		}
		try {
			const response = await fetch("/api/assistant/voice", {
				method: "POST",
				body: formData,
				signal: controller.signal
			});
			const body = await parseResponse(response);
			if (!response.ok) {
				throw apiError(body, response.status);
			}
			applyVoiceResponse(body);
			await playResponse();
		}
		catch (error) {
			handleRequestError(error, "Voice request failed.");
		}
		finally {
			endRequest(controller);
		}
	}

	async function submitText(event) {
		event.preventDefault();
		const message = els.textInput.value.trim();
		if (!message) {
			showError("Type a message before sending.");
			return;
		}
		if (message.length > 10000) {
			showError("Text messages must be 10,000 characters or fewer.");
			return;
		}
		stopPlayback();
		state.latestAudioUrl = null;
		state.latestAudioExpiredAt = null;
		state.latestAudioMimeType = null;
		updatePlaybackButtons();
		const controller = beginRequest("processing", "Sending text request...");
		clearError();
		setText(els.transcript, message, false);
		try {
			const payload = { message };
			if (state.conversationId) {
				payload.conversationId = state.conversationId;
			}
			const response = await fetch("/api/assistant/chat", {
				method: "POST",
				headers: { "Content-Type": "application/json" },
				body: JSON.stringify(payload),
				signal: controller.signal
			});
			const body = await parseResponse(response);
			if (!response.ok) {
				throw apiError(body, response.status);
			}
			state.conversationId = body.conversationId || state.conversationId;
			writeConversationId();
			setText(els.response, body.response || "Mave returned an empty response.", false);
			els.metadata.textContent = metadataText(body);
			renderPendingAction(body.pendingAction);
			els.textInput.value = "";
			setPhase("idle", "Text response received.");
		}
		catch (error) {
			handleRequestError(error, "Text request failed.");
		}
		finally {
			endRequest(controller);
		}
	}

	function applyVoiceResponse(body) {
		state.conversationId = body.conversationId || state.conversationId;
		writeConversationId();
		state.latestAudioUrl = safeAudioUrl(body.audio && body.audio.url);
		state.latestAudioExpiredAt = body.audio && body.audio.expiresAt;
		state.latestAudioMimeType = body.audio && body.audio.contentType;
		setText(els.transcript, body.transcript || "No speech was recognized.", !body.transcript);
		setText(els.response, body.response || "Mave returned an empty response.", !body.response);
		els.metadata.textContent = metadataText(body);
		renderPendingAction(body.pendingAction);
		updatePlaybackButtons();
	}

	function renderPendingAction(pendingAction) {
		els.pendingActionPanel.replaceChildren();
		els.pendingActionPanel.hidden = true;
		if (!pendingAction || !pendingAction.id) {
			return;
		}
		const title = document.createElement("h3");
		title.textContent = "Mave wants to perform an action";
		const summary = document.createElement("p");
		summary.textContent = pendingAction.summary || "An action is waiting for confirmation.";
		const expires = document.createElement("p");
		expires.className = "pending-action__meta";
		expires.textContent = pendingAction.expiresAt
			? `Expires: ${new Date(pendingAction.expiresAt).toLocaleTimeString()}`
			: "This action expires soon.";
		const status = document.createElement("p");
		status.className = "pending-action__status";
		status.textContent = "Awaiting confirmation.";
		const actions = document.createElement("div");
		actions.className = "actions";
		const confirm = document.createElement("button");
		confirm.type = "button";
		confirm.textContent = "Confirm";
		const cancel = document.createElement("button");
		cancel.type = "button";
		cancel.className = "secondary";
		cancel.textContent = "Cancel";
		confirm.addEventListener("click", () => confirmPendingAction(pendingAction.id, confirm, cancel, status));
		cancel.addEventListener("click", () => rejectPendingAction(pendingAction.id, confirm, cancel, status));
		actions.append(confirm, cancel);
		els.pendingActionPanel.append(title, summary, expires, status, actions);
		els.pendingActionPanel.hidden = false;
	}

	async function confirmPendingAction(actionId, confirmButton, cancelButton, status) {
		confirmButton.disabled = true;
		cancelButton.disabled = true;
		status.textContent = "Confirming and executing...";
		stopPlayback();
		try {
			const response = await fetch(`/api/assistant/actions/${encodeURIComponent(actionId)}/confirm`, {
				method: "POST"
			});
			const body = await parseResponse(response);
			if (!response.ok) {
				throw apiError(body, response.status);
			}
			status.textContent = body.message || `Action ${body.status || "completed"}.`;
			setPhase("idle", body.status === "EXECUTED" ? "Action executed." : "Action finished.");
		}
		catch (error) {
			status.textContent = error.message || "Action failed.";
			showError(error.message || "Action confirmation failed.");
			setPhase("idle", "Action confirmation failed.");
		}
	}

	async function rejectPendingAction(actionId, confirmButton, cancelButton, status) {
		confirmButton.disabled = true;
		cancelButton.disabled = true;
		status.textContent = "Cancelling...";
		try {
			const response = await fetch(`/api/assistant/actions/${encodeURIComponent(actionId)}/reject`, {
				method: "POST"
			});
			const body = await parseResponse(response);
			if (!response.ok) {
				throw apiError(body, response.status);
			}
			status.textContent = body.message || "The action was cancelled.";
			setPhase("idle", "Action cancelled.");
		}
		catch (error) {
			status.textContent = error.message || "Cancellation failed.";
			showError(error.message || "Action cancellation failed.");
			setPhase("idle", "Action cancellation failed.");
		}
	}

	async function playResponse() {
		if (!state.latestAudioUrl) {
			showError("Mave did not return a playable audio URL.");
			return;
		}
		stopPlayback();
		setPhase("playing", "Loading response audio...");
		try {
			const audioResponse = await fetch(state.latestAudioUrl, { cache: "no-store" });
			if (!audioResponse.ok) {
				throw new Error(audioResponse.status === 404
					? "Generated audio is missing or expired. Send a new request to regenerate it."
					: "Generated audio could not be retrieved.");
			}
			const audioBlob = await audioResponse.blob();
			state.latestAudioObjectUrl = URL.createObjectURL(audioBlob);
			els.audio.src = state.latestAudioObjectUrl;
			await els.audio.play();
			setPhase("playing", "Playing response.");
		}
		catch (error) {
			setPhase("idle", "Audio is ready if playback is allowed.");
			showError(error.name === "NotAllowedError"
				? "Browser autoplay was blocked. Use Replay response to play the audio."
				: safeErrorText(error.message || "Audio playback failed."));
		}
		finally {
			updatePlaybackButtons();
		}
	}

	function replayResponse() {
		clearError();
		playResponse();
	}

	function stopPlayback() {
		if (els.audio) {
			els.audio.pause();
			els.audio.removeAttribute("src");
			els.audio.load();
		}
		if (state.latestAudioObjectUrl) {
			URL.revokeObjectURL(state.latestAudioObjectUrl);
			state.latestAudioObjectUrl = null;
		}
		updatePlaybackButtons();
	}

	async function checkVoiceHealth() {
		els.health.dataset.status = "checking";
		els.healthLabel.textContent = "Checking voice...";
		try {
			const response = await fetch("/api/assistant/voice/health", { cache: "no-store" });
			const body = await parseResponse(response);
			if (!response.ok) {
				throw apiError(body, response.status);
			}
			state.voiceHealth = body;
			if (body.ready) {
				els.health.dataset.status = "ready";
				els.healthLabel.textContent = "Voice ready";
			}
			else {
				els.health.dataset.status = "unavailable";
				els.healthLabel.textContent = healthUnavailableText(body);
			}
		}
		catch {
			els.health.dataset.status = "unavailable";
			els.healthLabel.textContent = "Voice health unavailable";
		}
	}

	function healthUnavailableText(health) {
		if (!health.voicePipelineEnabled) {
			return "Voice disabled";
		}
		const unavailable = [];
		if (health.transcription && !health.transcription.available) unavailable.push("transcription");
		if (health.ai && !health.ai.available) unavailable.push("AI");
		if (health.speech && !health.speech.available) unavailable.push("speech");
		return unavailable.length ? `Voice unavailable - ${unavailable.join(", ")}` : "Voice degraded";
	}

	function beginRequest(phase, message) {
		cancelActiveRequest(false);
		const controller = new AbortController();
		state.activeRequestController = controller;
		setPhase(phase, message);
		updateUi(message);
		return controller;
	}

	function endRequest(controller) {
		if (state.activeRequestController === controller) {
			state.activeRequestController = null;
		}
		updateUi();
	}

	function cancelActiveRequest(showMessage = true) {
		if (state.activeRequestController) {
			state.activeRequestController.abort();
			state.activeRequestController = null;
			if (showMessage) {
				setPhase("idle", "Request cancelled.");
			}
		}
	}

	function setPhase(phase, message) {
		state.phase = phase;
		updateUi(message);
	}

	function updateUi(message) {
		const busy = Boolean(state.activeRequestController);
		const recording = state.phase === "recording";
		els.talkButton.dataset.phase = recording ? "recording" : busy ? "processing" : state.phase;
		els.talkButton.disabled = busy || state.phase === "disabled";
		els.talkButton.setAttribute("aria-pressed", String(recording));
		els.talkButtonLabel.textContent = recording ? "Recording. Release to send." : "Hold to talk to Mave";
		els.status.textContent = message || statusForPhase();
		els.cancelButton.hidden = !busy;
		els.sendTextButton.disabled = busy;
		els.textInput.disabled = busy;
		els.conversationStatus.textContent = state.conversationId ? "Continuing conversation" : "New conversation";
		updatePlaybackButtons();
	}

	function statusForPhase() {
		return {
			idle: "Ready when you are.",
			requesting_permission: "Requesting microphone permission...",
			recording: "Listening... release to send.",
			uploading: "Sending audio...",
			processing: "Mave is processing...",
			playing: "Playing response.",
			error: "An error occurred.",
			disabled: "Microphone recording unavailable."
		}[state.phase] || "Ready when you are.";
	}

	function updatePlaybackButtons() {
		els.replayButton.disabled = !state.latestAudioUrl || Boolean(state.activeRequestController);
		els.stopButton.disabled = !els.audio || els.audio.paused;
	}

	function startRecordingTimer() {
		stopRecordingTimer();
		updateRecordingTimer();
		state.recordingTimerId = window.setInterval(updateRecordingTimer, 250);
	}

	function stopRecordingTimer() {
		if (state.recordingTimerId) {
			window.clearInterval(state.recordingTimerId);
			state.recordingTimerId = null;
		}
		if (state.maxRecordingTimerId) {
			window.clearTimeout(state.maxRecordingTimerId);
			state.maxRecordingTimerId = null;
		}
	}

	function updateRecordingTimer() {
		const elapsedMs = state.recordingStartedAt ? Date.now() - state.recordingStartedAt : 0;
		els.timer.textContent = formatDuration(elapsedMs);
	}

	function formatDuration(milliseconds) {
		const seconds = Math.floor(milliseconds / 1000);
		return `${String(Math.floor(seconds / 60)).padStart(2, "0")}:${String(seconds % 60).padStart(2, "0")}`;
	}

	function cleanupMediaStream() {
		if (state.audioProcessor) {
			state.audioProcessor.disconnect();
			state.audioProcessor.onaudioprocess = null;
		}
		if (state.audioSource) {
			state.audioSource.disconnect();
		}
		if (state.silentGain) {
			state.silentGain.disconnect();
		}
		if (state.audioContext) {
			state.audioContext.close().catch(() => {});
		}
		if (state.mediaStream) {
			state.mediaStream.getTracks().forEach((track) => track.stop());
		}
		if (state.audioProcessor) {
			state.audioProcessor.disconnect();
			state.audioProcessor.onaudioprocess = null;
		}
		if (state.audioSource) {
			state.audioSource.disconnect();
		}
		if (state.audioContext && state.audioContext.state !== "closed") {
			state.audioContext.close().catch(() => {
				// Closing the audio context is best-effort cleanup.
			});
		}
		state.mediaStream = null;
		state.audioContext = null;
		state.audioSource = null;
		state.audioProcessor = null;
		state.silentGain = null;
		state.audioBuffers = [];
		state.audioSampleRate = null;
		state.submitAfterStop = false;
		state.recordingStartedAt = null;
		state.isPointerRecording = false;
		state.isKeyboardRecording = false;
		state.activePointerId = null;
	}

	function cleanupAll() {
		cancelActiveRequest(false);
		stopRecordingWithoutSubmit("Recording cancelled.");
		stopPlayback();
	}

	function clearConversation() {
		cancelActiveRequest(false);
		stopRecordingWithoutSubmit("Ready when you are.");
		stopPlayback();
		state.conversationId = null;
		state.latestAudioUrl = null;
		state.latestAudioExpiredAt = null;
		state.latestAudioMimeType = null;
		sessionStorage.removeItem(SESSION_KEY);
		setText(els.transcript, "Your recognized transcript will appear here.", true);
		setText(els.response, "Mave's response will appear here.", true);
		renderPendingAction(null);
		els.metadata.textContent = "";
		els.textInput.value = "";
		clearError();
		setPhase("idle", "Conversation cleared. Ready for a new request.");
	}

	function setText(element, value, empty) {
		element.textContent = value;
		element.classList.toggle("empty", Boolean(empty));
	}

	function showError(message) {
		els.error.textContent = safeErrorText(message);
		els.error.hidden = false;
	}

	function clearError() {
		els.error.textContent = "";
		els.error.hidden = true;
	}

	function safeErrorText(value) {
		return String(value || "Something went wrong.").replace(/\s+/g, " ").trim();
	}

	function microphoneErrorMessage(error) {
		if (!window.isSecureContext) {
			return "Microphone capture requires localhost or HTTPS.";
		}
		if (!error || !error.name) {
			return "Microphone access failed.";
		}
		if (error.name === "NotAllowedError" || error.name === "SecurityError") {
			return "Microphone permission was denied. Allow microphone access in your browser settings.";
		}
		if (error.name === "NotFoundError" || error.name === "DevicesNotFoundError") {
			return "No microphone was detected.";
		}
		if (error.name === "NotReadableError" || error.name === "TrackStartError") {
			return "The microphone is already in use or could not be read.";
		}
		return "Microphone access failed. Use the text input or try another browser.";
	}

	async function parseResponse(response) {
		const contentType = response.headers.get("content-type") || "";
		if (contentType.includes("application/json")) {
			return response.json();
		}
		return { message: response.ok ? "" : "The server returned an unexpected response." };
	}

	function apiError(body, status) {
		const message = mapApiError(body, status);
		const error = new Error(message);
		error.stage = body && body.stage;
		return error;
	}

	function mapApiError(body, status) {
		const stage = body && body.stage;
		const message = body && body.message;
		if (stage === "TRANSCRIPTION") {
			return message || "Mave could not transcribe the audio.";
		}
		if (stage === "AI") {
			return message || "Mave could not generate a response.";
		}
		if (stage === "SYNTHESIS") {
			return message || "Mave generated text, but audio synthesis failed.";
		}
		if (status === 413) {
			return "The recording is too large. Try a shorter request.";
		}
		if (status === 415 || (message && message.toLowerCase().includes("unsupported"))) {
			return message || "This audio format is not supported.";
		}
		return message || (body && body.error) || "Request failed.";
	}

	function handleRequestError(error, fallback) {
		if (error.name === "AbortError") {
			setPhase("idle", "Request cancelled.");
			return;
		}
		setPhase("idle", fallback);
		showError(error.message || fallback);
	}

	function safeAudioUrl(rawUrl) {
		if (!rawUrl) {
			return null;
		}
		try {
			const resolved = new URL(rawUrl, window.location.origin);
			if (resolved.origin !== window.location.origin) {
				throw new Error("Generated audio URL must be same-origin.");
			}
			if (!resolved.pathname.startsWith("/api/assistant/audio/")) {
				throw new Error("Generated audio URL is not a Mave audio endpoint.");
			}
			return `${resolved.pathname}${resolved.search}`;
		}
		catch (error) {
			showError(error.message);
			return null;
		}
	}

	function metadataText(body) {
		const pieces = [];
		if (body.provider) pieces.push(`Provider: ${body.provider}`);
		if (body.detectedLanguage) pieces.push(`Language: ${body.detectedLanguage}`);
		if (body.timings && Number.isFinite(body.timings.totalMs)) pieces.push(`Total: ${body.timings.totalMs} ms`);
		if (state.latestAudioExpiredAt) pieces.push(`Audio expires: ${new Date(state.latestAudioExpiredAt).toLocaleTimeString()}`);
		return pieces.join(" | ");
	}

	function encodeWav(sampleChunks, sampleRate) {
		const samples = flattenSamples(sampleChunks);
		const bytesPerSample = 2;
		const dataSize = samples.length * bytesPerSample;
		const buffer = new ArrayBuffer(44 + dataSize);
		const view = new DataView(buffer);
		writeAscii(view, 0, "RIFF");
		view.setUint32(4, 36 + dataSize, true);
		writeAscii(view, 8, "WAVE");
		writeAscii(view, 12, "fmt ");
		view.setUint32(16, 16, true);
		view.setUint16(20, 1, true);
		view.setUint16(22, 1, true);
		view.setUint32(24, sampleRate, true);
		view.setUint32(28, sampleRate * bytesPerSample, true);
		view.setUint16(32, bytesPerSample, true);
		view.setUint16(34, 16, true);
		writeAscii(view, 36, "data");
		view.setUint32(40, dataSize, true);
		let offset = 44;
		for (const sample of samples) {
			const clamped = Math.max(-1, Math.min(1, sample));
			view.setInt16(offset, clamped < 0 ? clamped * 0x8000 : clamped * 0x7FFF, true);
			offset += bytesPerSample;
		}
		return new Blob([view], { type: WAV_MIME_TYPE });
	}

	function flattenSamples(sampleChunks) {
		const length = sampleChunks.reduce((total, chunk) => total + chunk.length, 0);
		const samples = new Float32Array(length);
		let offset = 0;
		for (const chunk of sampleChunks) {
			samples.set(chunk, offset);
			offset += chunk.length;
		}
		return samples;
	}

	function writeAscii(view, offset, value) {
		for (let index = 0; index < value.length; index++) {
			view.setUint8(offset + index, value.charCodeAt(index));
		}
	}

	function readConversationId() {
		try {
			return sessionStorage.getItem(SESSION_KEY);
		}
		catch {
			return null;
		}
	}

	function writeConversationId() {
		try {
			if (state.conversationId) {
				sessionStorage.setItem(SESSION_KEY, state.conversationId);
			}
		}
		catch {
			// Session persistence is optional.
		}
	}
})();
