package ai.openclaw.app.standalone

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody

internal data class ArisImagePrompt(val description: String, val selfie: Boolean)

internal object ArisImages {
  const val accountKey = "aris.images.account"
  const val tokenKey = "aris.images.token"
  const val lookKey = "aris.images.look"
  const val defaultLook = "fictional adult Indian woman aged 25, expressive brown eyes, wavy dark hair, small silver earrings, warm smile"
  private val portrait = Regex("""^(?:aris[, ]+)?(?:/selfie|(?:send |show |take |generate )?(?:me )?(?:a |your )?selfie|apni (?:photo|selfie) (?:bhejo|bhej|dikhao)|अपनी फोटो भेजो)(?:[ ,:]+(.*)|[.!]?)$""", RegexOption.IGNORE_CASE)
  private val picture = Regex("""^(?:aris[, ]+)?(?:/image|(?:generate|create|make|draw) (?:me )?(?:an? )?(?:image|photo|picture|poster|wallpaper)(?: of)?|image banao|photo banao|तस्वीर बनाओ)[ ,:]+(.+)$""", RegexOption.IGNORE_CASE)
  fun parse(text: String): ArisImagePrompt? {
    val input = text.trim().replace(Regex("""\s+"""), " ")
    portrait.matchEntire(input)?.let { return ArisImagePrompt(it.groupValues[1].trim(), true) }
    picture.matchEntire(input)?.let { return ArisImagePrompt(it.groupValues[1].trim(), false) }
    return null
  }
  fun validAccount(account: String) = account.matches(Regex("[a-fA-F0-9]{32}"))
  fun folder(context: Context) = File(context.noBackupFilesDir, "aris-images")
  fun reference(context: Context) = File(folder(context), "portrait.jpg")
  fun file(context: Context, id: String): File {
    require(id.matches(Regex("[a-f0-9-]{36}")))
    return File(folder(context), "$id.jpg")
  }
  fun imageBytes(body: String): ByteArray {
    val root = Json.parseToJsonElement(body) as JsonObject
    val data = (root["result"] as? JsonObject) ?: root
    val encoded = (data["image"] as? JsonPrimitive)?.contentOrNull ?: throw ArisChatException("No image returned. Try a different description.")
    return Base64.getDecoder().decode(encoded.substringAfter("base64,"))
  }
  private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
    .retryOnConnectionFailure(false).readTimeout(100, TimeUnit.SECONDS).callTimeout(110, TimeUnit.SECONDS).build()

  suspend fun generate(context: Context, account: String, token: String, input: ArisImagePrompt, look: String): String = withContext(Dispatchers.IO) {
    if (!validAccount(account) || token.isBlank() || token.any { it.isWhitespace() || it.isISOControl() }) throw ArisChatException("Check Cloudflare account ID and API token in Settings.")
    val ref = reference(context).takeIf { input.selfie && it.isFile }
    val prompt = if (input.selfie) {
      val identity = if (ref == null) look.ifBlank { defaultLook } else "Use the same adult woman as image 0. Preserve her facial identity, hair and features."
      "Candid smartphone selfie of ARIS, a fictional adult woman. $identity Natural light, realistic skin texture. ${input.description}"
    } else input.description
    if (prompt.length > 2000) throw ArisChatException("Shorten the image description to under 1,500 characters.")
    val form = MultipartBody.Builder().setType(MultipartBody.FORM)
      .addFormDataPart("prompt", prompt).addFormDataPart("width", "1024").addFormDataPart("height", "1024")
    if (ref != null) form.addFormDataPart("input_image_0", "portrait.jpg", ref.asRequestBody("image/jpeg".toMediaType()))
    val request = Request.Builder().url("https://api.cloudflare.com/client/v4/accounts/$account/ai/run/@cf/black-forest-labs/flux-2-klein-4b")
      .header("Authorization", "Bearer $token").post(form.build()).build()
    val bytes = client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) throw ArisChatException(when (response.code) {
        401, 403, 404 -> "Check Cloudflare account ID and Workers AI token permissions."
        429 -> "Image quota or rate limit reached. Please try later."
        else -> "Cloudflare image request failed (HTTP ${response.code}). Try a different prompt."
      })
      val source = response.body.source()
      if (source.request(16_777_217L)) throw ArisChatException("Image response too large.")
      if (response.body.contentType()?.type == "image") source.readByteArray() else imageBytes(source.readUtf8())
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth !in 1..2048 || bounds.outHeight !in 1..2048) throw ArisChatException("Invalid image response.")
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw ArisChatException("Unable to read image.")
    val id = UUID.randomUUID().toString()
    folder(context).mkdirs()
    try { file(context, id).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 96, it)) } }
    finally { bitmap.recycle() }
    id
  }
}
