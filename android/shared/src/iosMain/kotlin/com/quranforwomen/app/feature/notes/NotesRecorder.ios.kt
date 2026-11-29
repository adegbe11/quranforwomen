package com.quranforwomen.app.feature.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.quranforwomen.app.platform.PlatformContext
import com.quranforwomen.app.platform.currentTimeMillis
import com.quranforwomen.app.platform.onMain
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeMeasurement
import platform.AVFAudio.AVAudioSessionModeSpokenAudio
import platform.AVFAudio.setActive
import platform.Speech.SFSpeechAudioBufferRecognitionRequest
import platform.Speech.SFSpeechRecognitionTask
import platform.Speech.SFSpeechRecognizer
import platform.Speech.SFSpeechRecognizerAuthorizationStatus

/**
 * Live transcription with SFSpeechRecognizer, on the iPhone where it can be. The audio is never
 * saved. A recognition task can end on its own (a long pause, or a time limit off the device),
 * so a fresh one starts and the words heard so far are kept.
 */
internal actual class NotesRecorder actual constructor(private val context: PlatformContext) {
    actual enum class State { idle, denied, recording, unavailable }

    private var stateNow by mutableStateOf(State.idle)
    private var transcriptNow by mutableStateOf("")
    private var startedAtNow by mutableStateOf<Long?>(null)
    actual val state: State get() = stateNow
    actual val transcript: String get() = transcriptNow
    actual val startedAt: Long? get() = startedAtNow

    actual val elapsedMinutes: Int
        get() {
            val start = startedAtNow ?: return 0
            return maxOf(1, ((currentTimeMillis() - start) / 60_000).toInt())
        }

    private val speech = SFSpeechRecognizer()
    private var engine: AVAudioEngine? = null
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null
    /** Text from earlier recognition tasks. */
    private var committed = ""
    private var current = ""
    private var failures = 0

    actual fun markDenied() { stateNow = State.denied }

    actual fun start() {
        if (!speech.isAvailable()) { stateNow = State.unavailable; return }
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayAndRecord, mode = AVAudioSessionModeMeasurement, options = AVAudioSessionCategoryOptionDefaultToSpeaker, error = null)
        session.setActive(true, error = null)
        val audio = AVAudioEngine()
        val input = audio.inputNode
        input.installTapOnBus(0u, bufferSize = 4096u, format = input.outputFormatForBus(0u)) { buffer, _ ->
            if (buffer != null) request?.appendAudioPCMBuffer(buffer)
        }
        audio.prepare()
        if (!audio.startAndReturnError(null)) {
            input.removeTapOnBus(0u)
            stateNow = State.unavailable
            return
        }
        engine = audio
        committed = ""
        current = ""
        failures = 0
        transcriptNow = ""
        startedAtNow = currentTimeMillis()
        stateNow = State.recording
        listen()
    }

    private fun listen() {
        val next = SFSpeechAudioBufferRecognitionRequest().apply {
            shouldReportPartialResults = true
            addsPunctuation = true
            if (speech.supportsOnDeviceRecognition) requiresOnDeviceRecognition = true
        }
        request = next
        current = ""
        task = speech.recognitionTaskWithRequest(next) { result, error ->
            onMain {
                if (stateNow != State.recording || request !== next) return@onMain
                result?.bestTranscription?.formattedString?.let {
                    current = it
                    failures = 0
                    transcriptNow = joined(it)
                }
                if (result?.isFinal() == true || error != null) {
                    if (error != null && current.isBlank()) failures++
                    commit()
                    if (failures < 5) listen() else stop()
                }
            }
        }
    }

    private fun joined(text: String) = if (committed.isEmpty()) text else "$committed $text"

    private fun commit() {
        val words = current.trim()
        if (words.isNotEmpty()) committed = joined(words)
        current = ""
        transcriptNow = committed
    }

    actual fun stop(): String {
        if (stateNow == State.recording) commit()
        stateNow = State.idle
        engine?.inputNode?.removeTapOnBus(0u)
        engine?.stop()
        request?.endAudio()
        task?.finish()
        engine = null; request = null; task = null
        // Back to playback, so recitation sounds right again.
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, mode = AVAudioSessionModeSpokenAudio, options = 0u, error = null)
        return committed.trim()
    }
}

@Composable
internal actual fun rememberMicrophoneRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onResult)
    return remember {
        {
            AVAudioSession.sharedInstance().requestRecordPermission { mic ->
                if (!mic) {
                    onMain { callback.value(false) }
                } else {
                    SFSpeechRecognizer.requestAuthorization { status ->
                        onMain { callback.value(status == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized) }
                    }
                }
            }
        }
    }
}
