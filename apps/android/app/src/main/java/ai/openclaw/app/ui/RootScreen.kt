package ai.openclaw.app.ui

import ai.openclaw.app.MainViewModel
import ai.openclaw.app.NodeApp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/** Chooses onboarding or the authenticated app shell from persisted app state. */
@Composable
fun RootScreen(viewModel: MainViewModel) {
  val onboardingCompleted by viewModel.onboardingCompleted.collectAsState()
  val features = rememberWindowDisplayFeatures()

  val context = LocalContext.current
  val prefs = remember(context) { (context.applicationContext as? NodeApp)?.prefs }
  var standalone by remember { mutableStateOf(prefs?.getString(arisModeKey) == "direct") }
  if (standalone) {
    ArisStandaloneScreen(onGatewayMode = {
      prefs?.putString(arisModeKey, "gateway")
      standalone = false
    })
    return
  }
  CompositionLocalProvider(LocalArisStandaloneEntry provides {
    prefs?.putString(arisModeKey, "direct")
    standalone = true
  }) {
    if (!onboardingCompleted) {
      FoldAwareContent(
        features = features,
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
      ) {
        OnboardingFlow(viewModel = viewModel, modifier = Modifier.fillMaxSize())
      }
    } else {
      ShellScreen(viewModel = viewModel, modifier = Modifier.fillMaxSize(), features = features)
    }
  }
}
