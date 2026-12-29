package ai.openclaw.app.ui

import ai.openclaw.app.NodeApp
import ai.openclaw.app.standalone.ArisDirectChat
import ai.openclaw.app.standalone.ArisGroq
import ai.openclaw.app.ui.design.ArisCoreState
import ai.openclaw.app.ui.design.ArisIntelligenceCore
import ai.openclaw.app.ui.design.ClawSecondaryButton
import android.speech.tts.TextToSpeech
import android.util.Xml
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val topics = listOf(
  "Local" to "Kangra OR Chamba OR Dharamshala when:7d",
  "India" to "India policy OR economy when:2d",
  "World" to "international affairs OR geopolitics when:2d",
  "Tech" to "AI OR cybersecurity OR space when:2d",
  "Study" to "international masters scholarships OR India internships when:14d",
)
private val ice = Color(0xFF6CEBFF)
private val quiet = Color(0xFF9AADCA)
@Serializable
internal data class ArisStory(val title: String, val link: String, val source: String, val date: String, val publishedMs: Long = 0L)

internal fun arisStories(input: InputStream): List<ArisStory> {
  val parser = Xml.newPullParser()
  parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
  parser.setInput(input, "UTF-8")
  val entries = mutableListOf<ArisStory>()
  var item: MutableMap<String, String>? = null
  val tags = setOf("title", "source", "pubDate", "link")
  while (entries.size < 300 && parser.next() != XmlPullParser.END_DOCUMENT) {
    val tag = parser.name ?: continue
    if (parser.eventType == XmlPullParser.START_TAG) {
      if (tag == "item") item = mutableMapOf()
      if (item != null && tag in tags) item[tag] = parser.nextText().trim()
    } else if (tag == "item" && parser.eventType == XmlPullParser.END_TAG) {
      val fields = item ?: continue
      item = null
      val link = fields["link"] ?: continue
      val uri = runCatching { URI(link) }.getOrNull() ?: continue
      if (uri.scheme != "https" || uri.host != "news.google.com" || uri.userInfo != null || uri.port != -1) continue
      val source = fields["source"].orEmpty().take(55)
      val title = fields["title"].orEmpty().removeSuffix(" - $source").take(240)
      val published = runCatching {
        ZonedDateTime.parse(fields["pubDate"].orEmpty(), DateTimeFormatter.RFC_1123_DATE_TIME)
          .toInstant().toEpochMilli()
      }.getOrDefault(0L)
      val date = if (published == 0L) "Date unknown" else briefingTime(published)
      if (title.isNotBlank()) entries.add(ArisStory(title, link, source, date, published))
    }
  }
  return entries.sortedByDescending { it.publishedMs }
    .distinctBy { it.title.trim().lowercase(Locale.ROOT) }
    .distinctBy { it.link }
    .take(8)
}

@Serializable
internal data class ArisBriefingSnapshot(val stories: List<ArisStory> = emptyList(), val summary: String = "", val updatedMs: Long = 0L)

private val briefingJson = Json { ignoreUnknownKeys = true }

internal fun briefingTime(timestamp: Long): String = java.time.Instant.ofEpochMilli(timestamp)
  .atZone(java.time.ZoneId.of("Asia/Kolkata")).format(DateTimeFormatter.ofPattern("dd MMM · HH:mm 'IST'", Locale.ENGLISH))

internal fun briefingStatus(previous: ArisBriefingSnapshot, result: ArisBriefingSnapshot): String {
  val checked = java.time.Instant.ofEpochMilli(result.updatedMs).atZone(java.time.ZoneId.of("Asia/Kolkata"))
    .format(DateTimeFormatter.ofPattern("dd MMM · HH:mm:ss 'IST'", Locale.ENGLISH))
  val titles = previous.stories.map { it.title.lowercase(Locale.ROOT) }.toSet()
  val count = result.stories.count { it.title.lowercase(Locale.ROOT) !in titles }
  val detail = when {
    result.stories.isEmpty() -> "AI search briefing"
    titles.isEmpty() -> "${result.stories.size} headlines · Newest first"
    count == 0 -> "No new headlines"
    count == 1 -> "1 new headline"
    else -> "$count new headlines"
  }
  return "$detail · Checked $checked"
}

private class FeedHttpError(val code: Int) : java.io.IOException()

private fun fetchBriefing(query: String): List<ArisStory> {
  val encoded = URLEncoder.encode(query, "UTF-8")
  val url = URI("https://news.google.com/rss/search?q=$encoded&hl=en-IN&gl=IN&ceid=IN:en").toURL()
  val connection = url.openConnection() as HttpURLConnection
  return try {
    connection.connectTimeout = 7000
    connection.readTimeout = 9000
    connection.instanceFollowRedirects = false
    connection.useCaches = false
    connection.setRequestProperty("Cache-Control", "no-cache, no-store")
    connection.setRequestProperty("User-Agent", "ARIS Android news reader")
    val code = connection.responseCode
    if (code != 200) throw FeedHttpError(code)
    connection.inputStream.buffered().use { arisStories(it) }
  } finally {
    connection.disconnect()
  }
}

@Composable
internal fun ArisBriefingButton() {
  var open by remember { mutableStateOf(false) }
  ClawSecondaryButton(text = "NEXUS  /  Daily briefing", onClick = { open = true }, modifier = Modifier.fillMaxWidth())
  if (open) {
    Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
      ArisBriefing { open = false }
    }
  }
}

@Composable
private fun ArisBriefing(close: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val browser = LocalUriHandler.current
  var topic by remember { mutableStateOf(0) }
  var refresh by remember { mutableStateOf(0) }
  val prefs = (context as NodeApp).prefs
  var snapshot by remember(topic) { mutableStateOf(ArisBriefingSnapshot()) }
  val stories = snapshot.stories
  var status by remember(topic) { mutableStateOf("") }
  var loading by remember(topic, refresh) { mutableStateOf(true) }
  var speaking by remember { mutableStateOf(false) }
  var voice by remember { mutableStateOf<TextToSpeech?>(null) }
  var ready by remember { mutableStateOf(false) }
  var notice by remember { mutableStateOf("") }
  DisposableEffect(context) {
    val engine = TextToSpeech(context) { result ->
      ready = result == TextToSpeech.SUCCESS
      if (!ready) notice = "Enable a speech engine in Android settings for audio."
    }
    voice = engine
    onDispose {
      engine.stop()
      engine.shutdown()
    }
  }
  LaunchedEffect(speaking) {
    if (speaking) {
      delay(700)
      while (voice?.isSpeaking == true) delay(300)
      speaking = false
    }
  }
  LaunchedEffect(topic) { while (true) { delay(15 * 60 * 1000L); refresh++ } }
  LaunchedEffect(topic, refresh) {
    val query = topics[topic].second
    voice?.stop()
    speaking = false
    loading = true
    val cacheKey = "aris.briefing.${topic}"
    snapshot = runCatching { briefingJson.decodeFromString<ArisBriefingSnapshot>(prefs.getString(cacheKey).orEmpty()) }.getOrDefault(ArisBriefingSnapshot())
    status = "Refreshing headlines…"
    val previous = snapshot
    var reason = "No headlines returned"
    try {
      val fresh = withContext(Dispatchers.IO) {
        var entries = emptyList<ArisStory>()
        for (term in listOf(query, query.replaceAfter("when:", "1d")).distinct()) {
          try {
            entries = fetchBriefing(term)
            if (entries.isNotEmpty()) break
          } catch (cancel: CancellationException) {
            throw cancel
          } catch (e: Exception) {
            reason = when (e) {
              is FeedHttpError -> "News feed HTTP ${e.code}"
              is java.net.UnknownHostException -> "News server unreachable"
              is java.net.SocketTimeoutException -> "News request timed out"
              is java.io.IOException -> "News connection failed"
              else -> "Unreadable news feed"
            }
            if (e is FeedHttpError && e.code == 429) break
          }
        }
        entries
      }
      val result = if (fresh.isNotEmpty()) {
        ArisBriefingSnapshot(stories = fresh, updatedMs = System.currentTimeMillis())
      } else {
        val provider = prefs.getString(providerName) ?: "Gemini"
        val key = when (provider) {
          "Gemini" -> prefs.getString(keyName)
          "Groq" -> prefs.getString(groqKeyName)
          else -> null
        }.orEmpty()
        if (key.isBlank()) error("No search provider")
        status = "$reason · Trying $provider search…"
        val model = prefs.getString(modelName) ?: ArisDirectChat.defaultModel
        val prompt = "Find 5 current news headlines for $query, with dates, publisher names and HTTPS links. Search the web and report only sourced recent facts."
        val answer = if (provider == "Groq") ArisGroq.answer(key, emptyList(), prompt, "", research = true)
        else ArisDirectChat.answer(key, model, emptyList(), prompt, "", research = true)
        if (!answer.grounded) error("No verified search sources")
        ArisBriefingSnapshot(summary = answer.text, updatedMs = System.currentTimeMillis())
      }
      snapshot = result
      status = briefingStatus(previous, result)
      runCatching { prefs.putString(cacheKey, briefingJson.encodeToString(result)) }
        .onFailure { status += " · Could not save offline" }
    } catch (cancel: CancellationException) {
      throw cancel
    } catch (_: Exception) {
      status = if (previous.updatedMs > 0) "$reason · Showing saved briefing from ${briefingTime(previous.updatedMs)}"
      else "$reason · No saved briefing. Please retry."
    } finally {
      loading = false
    }
  }
  Column(Modifier.fillMaxSize().background(Color(0xFF060E1C)).safeDrawingPadding().padding(horizontal = 18.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
      Text("A.R.I.S.   /   NEXUS", color = ice, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp, fontSize = 13.sp)
      TextButton(onClick = close) { Text("Close", color = quiet) }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Daily briefing", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
      Text("Kangra  ·  Chamba     /     Himachal Pradesh", color = quiet, fontSize = 13.sp)
      val mode = when {
        speaking -> ArisCoreState.Speaking
        loading -> ArisCoreState.Researching
        stories.isEmpty() && snapshot.summary.isBlank() -> ArisCoreState.Failure
        else -> ArisCoreState.Ready
      }
      Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        ArisIntelligenceCore(mode, Modifier.size(132.dp))
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(enabled = ready && (stories.isNotEmpty() || snapshot.summary.isNotBlank()), onClick = {
          if (speaking) {
            voice?.stop()
            speaking = false
          } else {
            val text = if (stories.isNotEmpty()) stories.joinToString(". ") { it.title } else snapshot.summary.take(TextToSpeech.getMaxSpeechInputLength())
            speaking = voice?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aris-news") == TextToSpeech.SUCCESS
            if (!speaking) notice = "Speech unavailable on this device."
          }
        }) { Text(if (speaking) "Stop audio" else "Read aloud", color = if (ready && (stories.isNotEmpty() || snapshot.summary.isNotBlank())) ice else quiet) }
        TextButton(onClick = { refresh++ }, enabled = !loading) { Text(if (loading) "Checking…" else "Refresh", color = ice) }
      }
      Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        topics.forEachIndexed { index, entry ->
          val active = index == topic
          val shape = RoundedCornerShape(16.dp)
          Text(entry.first, color = if (active) Color(0xFF071121) else quiet,
            modifier = Modifier.background(if (active) ice else Color.Transparent, shape)
              .border(1.dp, if (active) ice else Color(0xFF253953), shape)
              .clickable { topic = index }.padding(horizontal = 15.dp, vertical = 10.dp))
        }
      }
      Text(status, color = if (loading) quiet else ice, fontSize = 13.sp)
      if (notice.isNotEmpty()) Text(notice, color = Color(0xFFFFCD84))
      if (snapshot.summary.isNotBlank()) SelectionContainer { Text(snapshot.summary, color = Color.White, fontSize = 15.sp) }
      stories.forEach { story ->
        Column(Modifier.fillMaxWidth().background(Color(0xFF0F1D32), RoundedCornerShape(15.dp)).clickable {
          runCatching { browser.openUri(story.link) }.onFailure { notice = "Could not open article." }
        }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
          Text(story.source + "  ↗", color = ice, fontSize = 12.sp)
          Text(story.title, color = Color.White, fontSize = 17.sp, lineHeight = 23.sp)
          Text(story.date, color = quiet, fontSize = 12.sp)
        }
      }
      Text("A.R.I.S.   /   Kartikay Vashisht\nNews via Google News or AI search", color = quiet, fontSize = 12.sp, modifier = Modifier.padding(vertical = 18.dp))
    }
  }
}
