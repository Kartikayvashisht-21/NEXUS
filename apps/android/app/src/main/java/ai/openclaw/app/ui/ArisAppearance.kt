package ai.openclaw.app.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val arisThemes = listOf("Midnight", "Aurora", "Eclipse", "Rose", "Ivory", "Crimson")
internal val arisOrbs = listOf("Liquid", "Neural", "Quantum", "Stardust", "Plasma", "Nebula")

internal fun arisColors(name: String) = if (name == "Ivory") lightColorScheme(
  primary = Color(0xFF384DB0), background = Color(0xFFFAF9F6), surface = Color(0xFFFAF9F6),
  primaryContainer = Color(0xFFE6EAFE), onPrimaryContainer = Color(0xFF182047),
) else {
  val (base, accent) = when (name) {
    "Aurora" -> Color(0xFF100F20) to Color(0xFF80E8CF)
    "Eclipse" -> Color.Black to Color(0xFFE3E5F2)
    "Rose" -> Color(0xFF1B111B) to Color(0xFFFFB5D8)
    "Crimson" -> Color(0xFF180D13) to Color(0xFFFF9197)
    else -> Color(0xFF080C16) to Color(0xFFA7CCFF)
  }
  darkColorScheme(primary = accent, onPrimary = Color(0xFF081020), background = base, surface = base,
    surfaceContainerHigh = androidx.compose.ui.graphics.lerp(base, accent, .09f),
    primaryContainer = androidx.compose.ui.graphics.lerp(base, accent, .15f),
    onPrimaryContainer = Color(0xFFF3F6FF), onBackground = Color(0xFFEFF2FB), onSurface = Color(0xFFEFF2FB))
}
