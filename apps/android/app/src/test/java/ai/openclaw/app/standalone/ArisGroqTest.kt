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
}
