package com.quranforwomen.app.feature.notes

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.quranforwomen.app.platform.PlatformContext
import com.quranforwomen.app.platform.currentTimeMillis
import java.util.Locale

@Composable
internal actual fun rememberMicrophoneRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onResult(granted) }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) onResult(true)
        else launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}


/**
 * Live transcription of a khutbah or class, on the phone where it can be (EXTRA_PREFER_OFFLINE).
 * The audio is never saved. Android ends a recognition session at each pause, so it quietly
 * starts a fresh one and keeps the words heard so far.
 */
internal actual class NotesRecorder actual constructor(private val context: PlatformContext) {
    actual enum class State { idle, denied, recording, unavailable }

    private var stateNow by mutableStateOf(State.idle)
    private var transcriptNow by mutableStateOf("")
    private var startedAtNow by mutableStateOf<Long?>(null)
    actual val state: State get() = stateNow
    actual val transcript: String get() = transcriptNow
    actual val startedAt: Long? get() = startedAtNow

    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    /** Text from earlier recognition sessions. */
    private var committed = ""
    /** Sessions in a row that failed outright. Stops a broken restart loop. */
    private var failures = 0

    actual val elapsedMinutes: Int
        get() {
            val start = startedAt ?: return 0
            return maxOf(1, ((currentTimeMillis() - start) / 60_000).toInt())
        }

    actual fun markDenied() { stateNow = State.denied }

    actual fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            stateNow = State.unavailable
            return
        }
        val r = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (r == null) {
            stateNow = State.unavailable
            return
        }
        r.setRecognitionListener(listener)
        recognizer = r
        transcriptNow = ""
        committed = ""
        failures = 0
        startedAtNow = currentTimeMillis()
        stateNow = State.recording
        listen()
    }

    /** Stops and returns the full transcript. */
    actual fun stop(): String {
        release()
        stateNow = State.idle
        return transcript
    }

    private fun release() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.let { r ->
            runCatching { r.cancel() }
            runCatching { r.destroy() }
        }
        recognizer = null
    }

    private fun listen() {
        if (state != State.recording) return
        runCatching { recognizer?.startListening(intent()) }.onFailure { fail() }
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
    }

    private fun joined(text: String): String = if (committed.isEmpty()) text else "$committed $text"

    /** Each session ends at a pause, which is where a sentence ends. */
    private fun asSentence(text: String): String {
        val t = text.trim().replaceFirstChar { it.uppercase() }
        if (t.isEmpty()) return t
        return if (t.last() in ".!?") t else "$t."
    }

    private fun restart(delayMillis: Long = 60) {
        handler.postDelayed({ listen() }, delayMillis)
    }

    private fun fail() {
        failures++
        if (failures >= 3) {
            // Recognition keeps failing straight away. Stop, and keep what we have.
            release()
            stateNow = State.unavailable
        } else {
            runCatching { recognizer?.cancel() }
            restart(300)
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            if (state != State.recording) return
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!text.isNullOrBlank()) transcriptNow = joined(text.trim())
        }

        override fun onResults(results: Bundle?) {
            if (state != State.recording) return
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!text.isNullOrBlank()) {
                transcriptNow = joined(asSentence(text))
                failures = 0
            } else if (transcript != committed) {
                // Keep the words shown from the last partial result.
                transcriptNow = joined(asSentence(transcript.removePrefix(committed)))
            }
            committed = transcript
            // Keep listening with a fresh session.
            restart()
        }

        override fun onError(error: Int) {
            if (state != State.recording) return
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    release()
                    stateNow = State.denied
                }
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    // A quiet moment in the talk. Keep anything shown, then listen again.
                    if (transcript != committed) {
                        transcriptNow = joined(asSentence(transcript.removePrefix(committed)))
                        committed = transcript
                    }
                    restart()
                }
                else -> {
                    if (transcript != committed) {
                        transcriptNow = joined(asSentence(transcript.removePrefix(committed)))
                        committed = transcript
                    }
                    fail()
                }
            }
        }
    }
}
