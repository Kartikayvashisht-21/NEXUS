package ai.openclaw.app.ui

import android.media.MediaDataSource
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal const val elevenKeyName = "aris.voice.key"
internal const val elevenVoiceName = "aris.voice.id"
internal const val elevenEnabled = "aris.voice.enabled"
private val speechClient = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
  .retryOnConnectionFailure(false).callTimeout(20, TimeUnit.SECONDS).build()

internal suspend fun elevenAudio(key: String, voice: String, text: String): MediaDataSource = withContext(Dispatchers.IO) {
  require(voice.matches(Regex("[A-Za-z0-9_-]{1,128}")) && key.isNotBlank())
  val body = buildJsonObject { put("text", text); put("model_id", "eleven_multilingual_v2") }
  val request = Request.Builder().url("https://api.elevenlabs.io/v1/text-to-speech/$voice")
    .header("xi-api-key", key).header("Accept", "audio/mpeg")
    .post(body.toString().toRequestBody("application/json".toMediaType())).build()
  val audio = speechClient.newCall(request).execute().use {
    check(it.isSuccessful)
    val source = it.body.source()
    check(!source.request(12_000_001L))
    source.readByteArray()
  }
  object : MediaDataSource() {
    override fun getSize(): Long = audio.size.toLong()
    override fun close() = Unit
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
      if (position < 0 || position >= audio.size) return -1
      val count = minOf(size, audio.size - position.toInt())
      audio.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
      return count
    }
  }
}
