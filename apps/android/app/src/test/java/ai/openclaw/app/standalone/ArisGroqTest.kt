package ai.openclaw.app.standalone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArisGroqTest {
  @Test fun toolSchemasAndModes() {
    val action = ArisGroq.body(emptyList(), "Open WhatsApp", "", true, false, false)
    assertTrue(action.contains("\"type\":\"object\""))
    assertTrue(action.contains("open_app"))
    val search = ArisGroq.body(emptyList(), "Today's news", "", false, true, false)
    assertTrue(search.contains("browser_search"))
    assertFalse(search.contains("open_app"))
  }
  @Test fun plainTextDoesNotClaimGrounding() {
    val response = ArisGroq.parse("""{"choices":[{"message":{"content":"A claim with https://example.com"}}]}""", false, true)
    assertFalse(response.grounded)
    assertTrue(response.text.contains("verify"))
  }
  @Test fun localActionRequiresApproval() {
    val result = ArisGroq.parse("""{"choices":[{"message":{"tool_calls":[{"function":{"name":"open_app","arguments":"{\"app\":\"whatsapp\"}"}}]}}]}""", true, false)
    assertEquals("open_app", result.action?.name)
    assertTrue(result.text.contains("approval"))
  }
  @Test fun routingAndDisplay() {
    val keys = mapOf("Gemini" to "a", "Groq" to "b", "OpenRouter" to "c")
    assertEquals(listOf("Groq", "OpenRouter"), arisRoute("Groq", true, keys, false))
    assertEquals(listOf("Gemini"), arisRoute("Gemini", false, keys, false))
    assertEquals(listOf("Gemini", "Groq"), arisRoute("Gemini", true, keys, true))
    assertEquals("Good `a**b**c`", arisDisplay("**Good** `a**b**c`"))
    assertTrue(ArisGroq.body(emptyList(), "hi", "", true, false, false, true).contains("openrouter/free"))
  }
  @Test fun fallbackOnlyOnTransientErrors() {
    kotlinx.coroutines.runBlocking {
      val events = mutableListOf<String>()
      val result = routedAnswer(listOf("Groq", "OpenRouter"), { events.add(it) }) {
        if (it == "Groq") throw ArisChatException("quota", true)
        ArisAnswer("OK")
      }
      assertEquals("OK", result.text)
      assertEquals(listOf("OpenRouter"), events)
      val error = runCatching {
        routedAnswer(listOf("Groq", "OpenRouter"), { events.add(it) }) { throw ArisChatException("denied") }
      }.exceptionOrNull()
      assertEquals("denied", error?.message)
      assertEquals(1, events.size)
    }
  }
  @Test fun imageCommandsAreExplicit() {
    assertEquals(ArisImagePrompt("a lake", false), ArisImages.parse("Generate an image of a lake"))
    assertEquals(ArisImagePrompt("in a cafe", true), ArisImages.parse("/selfie in a cafe"))
    assertEquals(ArisImagePrompt("", true), ArisImages.parse("ARIS, apni selfie bhejo"))
    assertEquals(null, ArisImages.parse("Can you generate images?"))
    assertEquals(null, ArisImages.parse("How do I take a selfie?"))
    assertFalse(ArisImages.validAccount("abc/../def"))
  }
  @Test fun imageResponseAndHistory() {
    assertEquals("abc", ArisImages.imageBytes("""{"result":{"image":"YWJj"}}""").decodeToString())
    assertEquals("abc", ArisImages.imageBytes("""{"image":"data:image/jpeg;base64,YWJj"}""").decodeToString())
    val history = listOf(ArisTurn("user", "/image a lake"), ArisTurn("model", "Generated", "private-id"))
    assertEquals(history, ArisDirectChat.readHistory(ArisDirectChat.writeHistory(history)))
    assertFalse(ArisGroq.body(history, "hello", "", false, false, false).contains("private-id"))
  }
}
