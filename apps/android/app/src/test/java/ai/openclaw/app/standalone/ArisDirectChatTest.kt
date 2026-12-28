package ai.openclaw.app.standalone

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArisDirectChatTest {
  @Test
  fun requestContainsConversationAndUserMemory() {
    val raw = ArisDirectChat.requestBody(
      listOf(ArisTurn("user", "Hi"), ArisTurn("model", "Hello")),
      "Write Kotlin",
      "Prefer concise replies",
    )
    val body = Json.parseToJsonElement(raw).jsonObject
    assertTrue(body.getValue("system_instruction").toString().contains("Prefer concise replies"))
    val contents = body.getValue("contents").jsonArray
    assertEquals(listOf("user", "model", "user"), contents.map { it.jsonObject.getValue("role").jsonPrimitive.content })
    assertTrue(contents.last().toString().contains("Write Kotlin"))
    assertFalse(raw.contains("apiKey"))
  }

  @Test
  fun onlyVisibleResponseTextIsReturned() {
    assertEquals("Hello\nworld", ArisDirectChat.parseReply(
      """{"candidates":[{"content":{"parts":[{"thought":true,"text":"private"},{"text":"Hello"},{"text":"world"}]}}]}""",
    ))
  }

  @Test
  fun savedHistoryIsBoundedAndRoundTrips() {
    val history = (0..40).flatMap { listOf(ArisTurn("user", "question $it"), ArisTurn("model", "answer $it")) }
    val restored = ArisDirectChat.readHistory(ArisDirectChat.writeHistory(history))
    assertEquals(24, restored.size)
    assertEquals("user", restored.first().role)
    assertEquals("answer 40", restored.last().text)
    assertTrue(ArisDirectChat.readHistory("invalid").isEmpty())
  }

  @Test
  fun modelCannotAlterEndpoint() {
    assertTrue(ArisDirectChat.validModel("gemini-3.5-flash-lite"))
    assertFalse(ArisDirectChat.validModel("gemini-foo:generateContent?key=secret"))
    assertFalse(ArisDirectChat.validModel("gemini-../../other"))
  }
}
