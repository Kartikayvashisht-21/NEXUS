package ai.openclaw.app.standalone

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArisActionsTest {
  @Test
  fun proposalsAreValidatedAndNotExecutedByParser() {
    val answer = ArisDirectChat.parseAnswer("""{"candidates":[{"content":{"parts":[{"functionCall":{"name":"github_issue","args":{"repo":"owner/project","title":"Bug","body":"Details"}}}]}}]}""")
    assertEquals("github_issue", answer.action?.name)
    assertTrue(answer.text.contains("approval"))
  }

  @Test
  fun traversalAndWorkflowWritesRejected() {
    fun check(path: String) = ArisActions.validate("github_write", Json.parseToJsonElement(
      """{"repo":"owner/project","branch":"feature","path":"$path","sha":"","body":"text","title":"Commit"}""",
    ).jsonObject)
    assertNull(check("../secret"))
    assertNull(check(".github/workflows/build.yml"))
    assertNotNull(check("src/Main.kt"))
  }

  @Test
  fun groundedSourcesAreFromApiMetadata() {
    val answer = ArisDirectChat.parseAnswer("""{"candidates":[{"content":{"parts":[{"text":"Research result"}]},"groundingMetadata":{"groundingChunks":[{"web":{"uri":"https://example.org/article","title":"An article"}}]}}]}""")
    assertTrue(answer.text.contains("https://example.org/article"))
    assertNull(answer.action)
  }

  @Test
  fun searchAndActionToolModesRemainSeparate() {
    val research = ArisDirectChat.requestBody(emptyList(), "News", "", research = true, actions = true)
    assertTrue(research.contains("googleSearch"))
    assertTrue(!research.contains("functionDeclarations"))
    val actions = ArisDirectChat.requestBody(emptyList(), "Open issue", "", actions = true)
    assertTrue(actions.contains("github_issue"))
  }
}
