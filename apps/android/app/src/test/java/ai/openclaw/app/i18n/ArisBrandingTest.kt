package ai.openclaw.app.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class ArisBrandingTest {
  @Test
  fun brandsOnlyAppOwnedLabelsAndPreservesTranslations() {
    assertEquals("A.R.I.S.", arisBrandedLabel("OpenClaw", "OpenClaw"))
    assertEquals("A.R.I.S. से बात करें", arisBrandedLabel("Talk or dictate with OpenClaw", "OpenClaw से बात करें"))
    assertEquals("How this phone appears to A.R.I.S.", arisBrandedLabel("How this phone appears to OpenClaw.", "How this phone appears to OpenClaw."))
    val attribution = "© 2026 OpenClaw Foundation — MIT License."
    assertEquals(attribution, arisBrandedLabel(attribution, attribution))
    val protocol = "The Gateway is older than this app. Update OpenClaw on the Gateway host, then retry."
    assertEquals(protocol, arisBrandedLabel(protocol, protocol))
  }
}
