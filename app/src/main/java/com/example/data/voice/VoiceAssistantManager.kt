package com.example.data.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.core.model.OrbVisualState
import com.llamatik.library.platform.WhisperBridge
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceUiState(
  val isListening: Boolean = false,
  val isSpeaking: Boolean = false,
  val partialTranscript: String = "",
  val finalTranscript: String = "",
  val lastSpokenReply: String = "",
  val rmsLevel: Float = 0f,
  val errorMessage: String? = null,
  val whisperOfflineReady: Boolean = false,
)

class VoiceAssistantManager(private val context: Context) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var speechRecognizer: SpeechRecognizer? = null
  private var textToSpeech: TextToSpeech? = null
  private var ttsReady = false
  private var whisperLoaded = false

  private val _state = MutableStateFlow(VoiceUiState())
  val state: StateFlow<VoiceUiState> = _state.asStateFlow()

  init {
    initTts()
    detectOptionalWhisperModel()
  }

  private fun initTts() {
    try {
      textToSpeech =
        TextToSpeech(context.applicationContext) { status ->
          ttsReady = (status == TextToSpeech.SUCCESS)
          textToSpeech?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) {
                _state.value = _state.value.copy(isSpeaking = true)
              }

              override fun onDone(utteranceId: String?) {
                _state.value = _state.value.copy(isSpeaking = false)
              }

              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                _state.value = _state.value.copy(isSpeaking = false)
              }
            }
          )
        }
    } catch (_: Throwable) {
      ttsReady = false
    }
  }

  private fun detectOptionalWhisperModel() {
    val whisperFile = File(context.filesDir, "nova_models/ggml-whisper-tiny.bin")
    if (whisperFile.exists()) {
      try {
        whisperLoaded = WhisperBridge.initModel(whisperFile.absolutePath)
        _state.value = _state.value.copy(whisperOfflineReady = whisperLoaded)
      } catch (_: Throwable) {
        whisperLoaded = false
      }
    }
  }

  fun startListening(languageTag: String, onFinalTranscript: (String) -> Unit) {
    mainHandler.post {
      stopSpeaking()
      if (!SpeechRecognizer.isRecognitionAvailable(context)) {
        _state.value =
          _state.value.copy(
            isListening = false,
            errorMessage = "Speech recognition service unavailable on this device.",
          )
        return@post
      }

      speechRecognizer?.destroy()
      speechRecognizer =
        SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
          setRecognitionListener(
            object : RecognitionListener {
              override fun onReadyForSpeech(params: Bundle?) {
                _state.value =
                  _state.value.copy(
                    isListening = true,
                    partialTranscript = "",
                    errorMessage = null,
                  )
              }

              override fun onBeginningOfSpeech() {}

              override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _state.value = _state.value.copy(rmsLevel = normalized)
              }

              override fun onBufferReceived(buffer: ByteArray?) {}

              override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
              }

              override fun onError(error: Int) {
                _state.value =
                  _state.value.copy(
                    isListening = false,
                    rmsLevel = 0f,
                    errorMessage = "Voice recognition error ($error)",
                  )
              }

              override fun onResults(results: Bundle?) {
                val matches =
                  results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val text = matches.firstOrNull().orEmpty().trim()
                _state.value =
                  _state.value.copy(
                    isListening = false,
                    rmsLevel = 0f,
                    finalTranscript = text,
                    partialTranscript = text,
                  )
                if (text.isNotBlank()) {
                  onFinalTranscript(text)
                }
              }

              override fun onPartialResults(partialResults: Bundle?) {
                val partial =
                  partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                  _state.value = _state.value.copy(partialTranscript = partial)
                }
              }

              override fun onEvent(eventType: Int, params: Bundle?) {}
            }
          )
        }

      val intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
          putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
      speechRecognizer?.startListening(intent)
    }
  }

  fun stopListening() {
    mainHandler.post {
      try {
        speechRecognizer?.stopListening()
      } catch (_: Exception) {}
      _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
    }
  }

  fun speak(text: String, languageTag: String, speechRate: Float) {
    val clean =
      text
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("[#*`_>|]"), " ")
        .trim()
    if (clean.isBlank()) return
    _state.value = _state.value.copy(lastSpokenReply = clean)
    if (!ttsReady) return
    mainHandler.post {
      val locale = Locale.forLanguageTag(languageTag)
      textToSpeech?.language = locale
      textToSpeech?.setSpeechRate(speechRate.coerceIn(0.6f, 1.8f))
      textToSpeech?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "nova_${System.currentTimeMillis()}")
    }
  }

  fun replayLast(languageTag: String, speechRate: Float) {
    val last = _state.value.lastSpokenReply
    if (last.isNotBlank()) speak(last, languageTag, speechRate)
  }

  fun stopSpeaking() {
    mainHandler.post {
      try {
        textToSpeech?.stop()
      } catch (_: Exception) {}
      _state.value = _state.value.copy(isSpeaking = false)
    }
  }

  fun currentOrbState(isThinking: Boolean, hasError: Boolean): OrbVisualState {
    val s = _state.value
    return when {
      hasError -> OrbVisualState.ERROR
      s.isListening -> OrbVisualState.LISTENING
      isThinking -> OrbVisualState.THINKING
      s.isSpeaking -> OrbVisualState.SPEAKING
      else -> OrbVisualState.IDLE
    }
  }

  fun release() {
    mainHandler.post {
      speechRecognizer?.destroy()
      textToSpeech?.shutdown()
    }
    if (whisperLoaded) {
      try {
        WhisperBridge.release()
      } catch (_: Throwable) {}
    }
  }
}
