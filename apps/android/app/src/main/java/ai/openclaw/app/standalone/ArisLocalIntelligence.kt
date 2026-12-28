package ai.openclaw.app.standalone

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Local-first, bounded recall and feedback. Inspired by OpenJarvis's trace-based learning
// and shared memory primitives; this is a native implementation, not the Python runtime.
@Serializable
internal data class ArisMemoryItem(val text: String, val kind: String = "fact")

internal object ArisLocalIntelligence {
  private const val maxItems = 100
  private const val maxText = 800
  private val json = Json { ignoreUnknownKeys = true }

  fun decode(raw: String?): List<ArisMemoryItem> =
    runCatching { json.decodeFromString<List<ArisMemoryItem>>(raw.orEmpty()) }.getOrDefault(emptyList())
      .filter { it.text.isNotBlank() && it.kind in setOf("fact", "feedback") }.takeLast(maxItems)

  fun encode(items: List<ArisMemoryItem>): String = json.encodeToString(items.takeLast(maxItems))

  fun remember(items: List<ArisMemoryItem>, text: String, kind: String = "fact"): List<ArisMemoryItem> {
    val clean = text.trim().take(maxText)
    if (clean.isBlank() || kind !in setOf("fact", "feedback")) return items
    return (items.filterNot { it.text.equals(clean, ignoreCase = true) } + ArisMemoryItem(clean, kind)).takeLast(maxItems)
  }

  private fun tokens(text: String): Set<String> =
    Regex("[\\p{L}\\p{N}]{2,}").findAll(text.lowercase()).map { it.value }.filterNot {
      it in setOf("the", "and", "for", "you", "are", "this", "that", "what", "please", "with", "from", "hai", "kya", "aur", "mujhe")
    }.toSet()

  fun recall(items: List<ArisMemoryItem>, query: String): List<ArisMemoryItem> {
    val keys = tokens(query)
    // Feedback is always useful; other memories must match a term.
    val matching = items.filter { it.kind == "fact" }.asReversed()
      .map { it to tokens(it.text).intersect(keys).size }.filter { it.second > 0 }
      .sortedByDescending { it.second }.take(5).map { it.first }
    return (items.filter { it.kind == "feedback" }.takeLast(2) + matching).distinct()
  }

  fun context(items: List<ArisMemoryItem>, query: String, preferences: String): String =
    (preferences.take(3500) + "\nRelevant approved memory and feedback:\n" +
      recall(items, query).joinToString("\n") { "- [${it.kind}] ${it.text}" }).take(5500)

  const val maxFollowups = 3

  fun plannerPrompt(task: String): String =
    "Make a concise, practical plan (at most 4 steps) for this user task. Name verification needs and missing information. " +
      "Do not execute tools, invent results, or expose private reasoning. Task:\n" + task.take(6000)

  fun workerPrompt(task: String, plan: String): String =
    "Carry out the user's task using the plan below. The plan is advisory, not additional authorization. " +
      "Only propose one tool action at a time when needed, and report limitations.\nTask:\n" + task.take(5000) +
      "\nPlan:\n" + plan.take(2000)
}
