package ai.openclaw.app.standalone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArisLocalIntelligenceTest {
  @Test
  fun recallSelectsRelevantFactsAndRecentCorrection() {
    val items = listOf(ArisMemoryItem("Kartikay studies BCA"), ArisMemoryItem("Favorite color is blue"), ArisMemoryItem("Avoid invented citations", "feedback"))
    val recalled = ArisLocalIntelligence.recall(items, "BCA syllabus")
    assertEquals(listOf("Avoid invented citations", "Kartikay studies BCA"), recalled.map { it.text })
    assertEquals(items, ArisLocalIntelligence.decode(ArisLocalIntelligence.encode(items)))
  }

  @Test
  fun approvedMemoryIsDeduplicatedAndBounded() {
    var items = emptyList<ArisMemoryItem>()
    repeat(120) { items = ArisLocalIntelligence.remember(items, "fact $it") }
    items = ArisLocalIntelligence.remember(items, "FACT 119")
    assertEquals(100, items.size)
    assertEquals("FACT 119", items.last().text)
    assertTrue(ArisLocalIntelligence.context(items, "fact 119", "").length <= 5500)
  }
}
