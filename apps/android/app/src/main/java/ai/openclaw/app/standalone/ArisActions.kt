package ai.openclaw.app.standalone

import java.util.Base64
import java.util.concurrent.TimeUnit
import java.time.OffsetDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal data class ArisAction(val name: String, val args: JsonObject) {
  fun field(key: String): String = (args[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
  fun preview(): String = args.entries.joinToString("\n\n") { (key, value) -> "$key: ${(value as? JsonPrimitive)?.contentOrNull.orEmpty()}" }
  val github: Boolean get() = name.startsWith("github_")
}

internal object ArisActions {
  private data class Definition(val description: String, val fields: Map<String, String>, val required: List<String>)
  private val repoFields = mapOf("repo" to "Repository owner/name")
  private val branchFields = repoFields + mapOf("branch" to "Explicit existing branch name", "path" to "Repository-relative file or directory path")
  private val definitions = linkedMapOf(
    "github_branches" to Definition("List repository branches", repoFields, listOf("repo")),
    "github_runs" to Definition("List recent GitHub Actions workflow runs and status", repoFields, listOf("repo")),
    "github_pr" to Definition("Open a pull request between existing branches after approval", repoFields + mapOf("head" to "Source branch", "base" to "Target branch", "title" to "Pull request title", "body" to "Description"), listOf("repo", "head", "base", "title", "body")),
    "github_list" to Definition("List open issues and pull requests for a repository", repoFields, listOf("repo")),
    "github_read" to Definition("Read a text file or list a directory. Result includes blob SHA for edits.", branchFields, listOf("repo", "branch", "path")),
    "github_issue" to Definition("Create a GitHub issue after approval", repoFields + mapOf("title" to "Issue title", "body" to "Issue description"), listOf("repo", "title", "body")),
    "github_write" to Definition("Commit one complete text file after approval. For edits use exact SHA returned by github_read; for new file use empty sha. Never invent SHA.", branchFields + mapOf("sha" to "Expected existing blob SHA or empty for new file", "body" to "Complete replacement text, not a patch", "title" to "Commit message"), listOf("repo", "branch", "path", "sha", "body", "title")),
    "open_app" to Definition("Open WhatsApp on the phone", mapOf("app" to "whatsapp"), listOf("app")),
    "phone_contact" to Definition("Find the requested contact locally and open a call, SMS or WhatsApp draft; the user confirms in the phone app.", mapOf("contact" to "Requested contact name", "channel" to "call, sms, or whatsapp", "body" to "Message text, empty for call"), listOf("contact", "channel", "body")),
    "remember_fact" to Definition("Save a durable user preference or fact only when the user asks to remember it", mapOf("body" to "Exact concise user-approved fact or preference"), listOf("body")),
    "calendar_event" to Definition("Prepare a calendar reminder for user to save, with explicit date and time", mapOf("title" to "Event or reminder title", "start" to "ISO-8601 timestamp with UTC offset, e.g. 2027-01-02T09:00:00+05:30", "body" to "Optional event notes"), listOf("title", "start", "body")),
  )

  fun declarations(openAi: Boolean = false): JsonArray = JsonArray(definitions.map { (name, def) ->
    buildJsonObject {
      put("name", name)
      put("description", def.description)
      put("parameters", buildJsonObject {
        put("type", if (openAi) "object" else "OBJECT")
        put("properties", buildJsonObject {
          def.fields.forEach { (field, desc) -> put(field, buildJsonObject { put("type", if (openAi) "string" else "STRING"); put("description", desc) }) }
        })
        put("required", JsonArray(def.required.map { JsonPrimitive(it) }))
      })
    }
  })

  fun validate(name: String, args: JsonObject): ArisAction? {
    val def = definitions[name] ?: return null
    if (args.keys != def.required.toSet() || args.values.any { it !is JsonPrimitive || !it.isString }) return null
    val a = ArisAction(name, args)
    if (args.keys.any { a.field(it).length > if (it == "body") 24000 else 512 }) return null
    if (a.github && !a.field("repo").matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) return null
    if (a.github && a.field("repo").split('/').any { it == "." || it == ".." }) return null
    if (name == "github_read" || name == "github_write") {
      val path = a.field("path")
      if (a.field("branch").isBlank() || path.split('/').any { it == "." || it == ".." } ||
        path.startsWith("/") || path.contains('\\') || path.any { it.isISOControl() } ||
        (path.isNotEmpty() && path.split('/').any { it.isEmpty() })) return null
      if (name == "github_write" && (path.isBlank() || path.startsWith(".github/workflows/") ||
          !a.field("sha").matches(Regex("([a-fA-F0-9]{40})?")))) return null
    }
    if (name in setOf("github_issue", "github_write", "github_pr", "calendar_event") && a.field("title").isBlank()) return null
    if (name == "github_pr" && (a.field("head").isBlank() || a.field("base").isBlank() || a.field("head") == a.field("base"))) return null
    if (name == "open_app" && a.field("app") != "whatsapp") return null
    if (name == "phone_contact" && (a.field("contact").isBlank() || a.field("channel") !in setOf("call", "sms", "whatsapp"))) return null
    if (name == "remember_fact" && (a.field("body").isBlank() || a.field("body").length > 800)) return null
    if (name == "calendar_event" && runCatching { OffsetDateTime.parse(a.field("start")) }.isFailure) return null
    return a
  }

  private val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
    .callTimeout(45, TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
  private val json = Json { ignoreUnknownKeys = true }
  private val media = "application/json".toMediaType()

  suspend fun github(action: ArisAction, token: String): String = withContext(Dispatchers.IO) {
    val a = validate(action.name, action.args) ?: throw ArisChatException("Invalid action.")
    if (!a.github) throw ArisChatException("Not a GitHub action.")
    if (token.isBlank() || token.length > 512 || token.any { it.isWhitespace() || it.isISOControl() }) throw ArisChatException("Add a fine-grained GitHub token in settings.")
    val url = "https://api.github.com/".toHttpUrl().newBuilder().addPathSegment("repos")
    a.field("repo").split('/').forEach { url.addPathSegment(it) }
    val request = Request.Builder().header("Authorization", "Bearer $token")
      .header("Accept", "application/vnd.github+json").header("X-GitHub-Api-Version", "2022-11-28")
    when (a.name) {
      "github_branches" -> url.addPathSegment("branches").addQueryParameter("per_page", "30")
      "github_runs" -> url.addPathSegment("actions").addPathSegment("runs").addQueryParameter("per_page", "15")
      "github_pr" -> {
        url.addPathSegment("pulls")
        request.post(buildJsonObject { listOf("head", "base", "title", "body").forEach { put(it, a.field(it)) } }.toString().toRequestBody(media))
      }
      "github_list" -> url.addPathSegment("issues").addQueryParameter("state", "open").addQueryParameter("per_page", "20")
      "github_issue" -> {
        url.addPathSegment("issues")
        request.post(buildJsonObject { put("title", a.field("title")); put("body", a.field("body")) }.toString().toRequestBody(media))
      }
      "github_read", "github_write" -> {
        url.addPathSegment("contents")
        a.field("path").split('/').filter { it.isNotEmpty() }.forEach { url.addPathSegment(it) }
        if (a.name == "github_read") url.addQueryParameter("ref", a.field("branch"))
        else request.put(buildJsonObject {
          put("branch", a.field("branch"))
          put("message", a.field("title"))
          put("content", Base64.getEncoder().encodeToString(a.field("body").toByteArray(Charsets.UTF_8)))
          if (a.field("sha").isNotBlank()) put("sha", a.field("sha"))
        }.toString().toRequestBody(media))
      }
    }
    client.newCall(request.url(url.build()).build()).execute().use { response ->
      if (!response.isSuccessful) throw ArisChatException("GitHub HTTP ${response.code}. Check token, repository, branch and SHA. No successful action confirmed.")
      val source = response.body.source()
      if (source.request(1_048_577L)) throw ArisChatException("GitHub response too large; choose a smaller file.")
      val value = json.parseToJsonElement(source.readUtf8())
      fun fields(obj: JsonObject, vararg keys: String) = keys.joinToString(" · ") { key -> (obj[key] as? JsonPrimitive)?.contentOrNull.orEmpty() }
      when (a.name) {
        "github_read" -> when (value) {
          is JsonArray -> value.take(80).mapNotNull { it as? JsonObject }.joinToString("\n") { fields(it, "type", "path", "sha") }
          is JsonObject -> {
            if ((value["encoding"] as? JsonPrimitive)?.contentOrNull != "base64") throw ArisChatException("Only small text files are supported.")
            val encoded = value["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val decoded = Base64.getMimeDecoder().decode(encoded)
            val content = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(decoded)).toString()
            if (content.length > 20000 || content.contains('\u0000')) throw ArisChatException("Choose a smaller text file.")
            "File: ${fields(value, "path", "sha")}\n$content"
          }
          else -> throw ArisChatException("Unexpected GitHub response.")
        }
        "github_list" -> (value as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.joinToString("\n") { fields(it, "number", "title", "html_url") }.ifBlank { "No open issues or pull requests." }
        "github_branches" -> (value as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.joinToString("\n") { fields(it, "name") }.ifBlank { "No branches returned." }
        "github_runs" -> ((value as? JsonObject)?.get("workflow_runs") as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
          .joinToString("\n") { fields(it, "name", "head_branch", "status", "conclusion", "html_url") }.ifBlank { "No workflow runs returned." }
        "github_pr" -> "GitHub confirmed pull request: ${fields(value as JsonObject, "number", "html_url")}"
        "github_issue" -> "GitHub confirmed issue: ${fields(value as JsonObject, "number", "html_url")}"
        else -> "GitHub confirmed commit: ${fields((value as JsonObject)["commit"] as JsonObject, "sha", "html_url")}"
      }
    }
  }
}
