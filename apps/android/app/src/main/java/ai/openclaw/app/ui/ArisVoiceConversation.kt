package ai.openclaw.app.ui

import ai.openclaw.app.voice.SpeechRecognitionListenerAdapter
import android.content.Context
import android.media.MediaPlayer
import ai.openclaw.app.NodeApp
import ai.openclaw.app.standalone.arisDisplay
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Foreground turn-based speech conversation. Recognition is never active while TTS speaks. */
internal class ArisVoiceConversation(
  private val context: Context,
  private val onText: (String) -> Unit,
  private val onFailure: (String) -> Unit,
) {
  private val prefs = (context.applicationContext as NodeApp).prefs
  private val scope = MainScope()
  private var audioJob: Job? = null
  private var player: MediaPlayer? = null
  private fun clearPlayer() {
    audioJob?.cancel()
    audioJob = null
    player?.release()
    player = null
  }
  fun interrupt() {
    stop()
    start()
  }
  private val main = Handler(Looper.getMainLooper())
  private var recognizer: SpeechRecognizer? = null
  private var engine: TextToSpeech? = null
  private var generation = 0
  private var closed = false
  private var ready = false
  var active by mutableStateOf(false)
    private set
  var listening by mutableStateOf(false)
    private set
  var speaking by mutableStateOf(false)
    private set
  var available by mutableStateOf(false)
    private set

  init {
    engine = TextToSpeech(context.applicationContext) { status ->
      main.post {
        if (!closed) {
          ready = status == TextToSpeech.SUCCESS
          available = ready
        }
      }
    }
    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
      override fun onStart(utteranceId: String?) = Unit
      override fun onDone(utteranceId: String?) { main.post { finishSpeech(utteranceId, false) } }
      @Suppress("OVERRIDE_DEPRECATION")
      override fun onError(utteranceId: String?) { main.post { finishSpeech(utteranceId, true) } }
    })
  }

  fun start() {
    if (closed || active) return
    if (!ready) { onFailure("Speech output is unavailable. Enable Android text-to-speech."); return }
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      onFailure("Speech recognition is unavailable. Enable a speech recognition service.")
      return
    }
    engine?.stop()
    speaking = false
    active = true
    listen()
  }

  private fun listen() {
    if (closed || !active || speaking || listening) return
    val id = ++generation
    try {
      val owner = SpeechRecognizer.createSpeechRecognizer(context)
      recognizer = owner
      owner.setRecognitionListener(object : SpeechRecognitionListenerAdapter() {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onResults(results: Bundle?) {
          if (closed || id != generation || !active) return
          releaseRecognition()
          val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
          if (text.isBlank()) fail("No speech detected. Tap Talk to try again.") else onText(text)
        }
        override fun onError(error: Int) {
          if (closed || id != generation || !active) return
          fail(if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) "Microphone permission is required." else "Speech recognition stopped. Tap Talk to retry.")
        }
      })
      listening = true
      owner.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      })
    } catch (_: Exception) {
      fail("Could not start speech recognition.")
    }
  }

  private fun releaseRecognition() {
    ++generation
    listening = false
    val old = recognizer
    recognizer = null
    runCatching { old?.destroy() }
  }

  fun say(text: String, resume: Boolean = active) {
    if (closed) return
    if (!ready) { fail("Speech output is unavailable."); return }
    releaseRecognition()
    clearPlayer()
    val speech = arisDisplay(text)
    val id = (++generation).toString()
    val key = prefs.getString(elevenKeyName).orEmpty()
    val voice = prefs.getString(elevenVoiceName).orEmpty()
    if (prefs.getString(elevenEnabled) == "true" && key.isNotBlank() && voice.isNotBlank() && speech.length <= 3500) {
      speaking = true
      fun fallback() {
        if (closed || id != generation.toString()) return
        player?.release()
        player = null
        onFailure("ElevenLabs unavailable. Using Android voice.")
        localSpeech(speech, resume, id)
      }
      audioJob = scope.launch {
        try {
          val audio = elevenAudio(key, voice, speech)
          if (closed || id != generation.toString()) return@launch
          val current = MediaPlayer()
          player = current
          current.setDataSource(audio)
          current.setOnPreparedListener { if (player === it) it.start() }
          current.setOnCompletionListener {
            if (player === it) {
              player = null
              it.release()
              finishSpeech("$id:final:$resume", false)
            }
          }
          current.setOnErrorListener { failed, _, _ -> if (player === failed) fallback(); true }
          current.prepareAsync()
        } catch (e: CancellationException) { throw e } catch (_: Exception) { fallback() }
      }
      return
    }
    localSpeech(speech, resume, id)
  }

  private fun localSpeech(text: String, resume: Boolean, id: String) {
    speaking = true
    // Android engines impose a per-utterance limit. Split on sentence/space boundaries.
    val chunks = arisSpeechChunks(text, TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3500))
    if (chunks.isEmpty()) { speaking = false; if (resume) listen(); return }
    for ((index, chunk) in chunks.withIndex()) {
      val final = index == chunks.lastIndex
      val utteranceId = if (final) "$id:final:$resume" else "$id:part"
      val result = engine?.speak(chunk, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, utteranceId)
      if (result != TextToSpeech.SUCCESS) { fail("Could not speak the reply."); return }
    }
  }

  private fun finishSpeech(id: String?, failed: Boolean) {
    if (closed || id == null || id.substringBefore(':') != generation.toString()) return
    if (failed) { fail("Speech output stopped."); return }
    if (id.contains(":final:")) {
      speaking = false
      if (active && id.endsWith(":true")) main.postDelayed({ listen() }, 300)
    }
  }

  private fun fail(message: String) {
    stop()
    onFailure(message)
  }

  fun stop() {
    active = false
    clearPlayer()
    releaseRecognition()
    speaking = false
    engine?.stop()
  }

  fun close() {
    stop()
    closed = true
    scope.cancel()
    engine?.shutdown()
    engine = null
    available = false
  }
}

internal fun arisSpeechChunks(text: String, limit: Int): List<String> {
  if (limit < 1) return emptyList()
  var remainder = text.trim().take(24000)
  val chunks = mutableListOf<String>()
  while (remainder.isNotEmpty()) {
    var end = remainder.length.coerceAtMost(limit)
    if (end < remainder.length) {
      val space = remainder.lastIndexOf(' ', end - 1)
      if (space > end / 2) end = space
      if (end > 0 && Character.isHighSurrogate(remainder[end - 1]) && end < remainder.length) end--
      if (end == 0) end = remainder.length.coerceAtMost(limit)
    }
    chunks += remainder.substring(0, end).trim()
    remainder = remainder.substring(end).trimStart()
  }
  return chunks.filter { it.isNotBlank() }
}
