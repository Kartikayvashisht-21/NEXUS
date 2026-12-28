package ai.openclaw.app.ui.design

import ai.openclaw.app.R
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

@Composable
internal fun ArisBrandMark(modifier: Modifier = Modifier) {
  Image(
    painter = painterResource(R.drawable.aris_launcher_foreground),
    contentDescription = null,
    modifier = modifier,
  )
}
