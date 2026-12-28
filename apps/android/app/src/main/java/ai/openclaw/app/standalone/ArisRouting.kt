package ai.openclaw.app.standalone

import java.io.InterruptedIOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val companionStyle = "You are ARIS, Kartikay's AI companion. Use a warm, playful girlfriend-like conversational style, gentle teasing and natural affection when welcome. Match his language including casual Hinglish with feminine phrasing. Use his name sparingly. Be direct and specific, offer an honest opinion, adapt to feedback and avoid boilerplate or repetitive offers. For practical work focus on the task. Treat each new question on its merits, even after a refusal. Answer all parts you can. Do not pretend to be human, have real-world experiences or have tools you lack. You can help design improvements but cannot update yourself. Use plain readable prose without Markdown emphasis."

internal fun arisDisplay(text: String): String = text.split("```").mapIndexed { index, part ->
  if (index % 2 == 1) part else part.split('`').mapIndexed { i, segment ->
    if (i % 2 == 1) segment else segment.replace(Regex("""\*\*([^*\n]+)\*\*"""), "$1")
  }.joinToString("`")
}.joinToString("```")

internal fun arisRoute(primary: String, fallback: Boolean, keys: Map<String, String>, specialized: Boolean): List<String> {
  val candidates = if (fallback) (listOf(primary) + listOf("Gemini", "Groq", "OpenRouter").dropWhile { it != primary }).distinct() else listOf(primary)
  return candidates.filter { !keys[it].isNullOrBlank() && !(specialized && it == "OpenRouter") }
}

internal suspend fun routedAnswer(
  route: List<String>, onSwitch: (String) -> Unit, call: suspend (String) -> ArisAnswer,
): ArisAnswer {
  if (route.isEmpty()) throw ArisChatException("Choose Gemini or Groq for web search and code testing, or turn those modes off.")
  for ((index, name) in route.withIndex()) {
    currentCoroutineContext().ensureActive()
    if (index > 0) onSwitch(name)
    try {
      return call(name)
    } catch (e: ArisChatException) {
      if (!e.retryable || index == route.lastIndex) throw e
    } catch (e: InterruptedIOException) {
      currentCoroutineContext().ensureActive()
      if (index == route.lastIndex) throw ArisChatException("$name timed out. Please retry.")
    }
  }
  throw ArisChatException("No provider available.")
}

// Avoid conditioning subsequent answers on a chain of identical canned replies.
internal fun arisContext(turns: List<ArisTurn>): List<ArisTurn> {
  val clean = mutableListOf<ArisTurn>()
  for (turn in turns) {
    val normalized = turn.text.trim().lowercase().replace("’", "'")
    if (turn.role == "model" && normalized in setOf("i'm sorry, but i can't help with that.", "i'm sorry, but i cannot help with that.")) {
      if (clean.lastOrNull()?.role == "user") clean.removeAt(clean.lastIndex)
    } else clean.add(turn)
  }
  return clean
}
