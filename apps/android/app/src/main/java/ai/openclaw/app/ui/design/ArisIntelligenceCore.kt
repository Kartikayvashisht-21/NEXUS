package ai.openclaw.app.ui.design

import ai.openclaw.app.R
import ai.openclaw.app.ui.rememberSystemAnimationsEnabled
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class ArisCoreState(
  val labelResource: Int,
  val motionScale: Float,
  val hueOffset: Float,
  val brightness: Float,
) {
  Ready(R.string.aris_state_ready, 0.36f, 0f, 1f),
  AwaitingApproval(R.string.aris_state_awaiting_approval, 0.74f, 38f, 1.08f),
  Listening(R.string.aris_state_listening, 0.72f, 300f, 1f),
  Thinking(R.string.aris_state_thinking, 1f, 190f, 1f),
  Executing(R.string.aris_state_executing, 1.12f, 150f, 1f),
  Speaking(R.string.aris_state_speaking, 0.88f, 325f, 1f),
  Disconnected(R.string.aris_state_disconnected, 0f, 0f, 0.34f),
}

internal fun resolveArisCoreState(
  gatewayConnected: Boolean,
  approvalPending: Boolean,
  microphoneListening: Boolean,
  speechPlaying: Boolean,
  toolExecuting: Boolean,
  agentRunning: Boolean,
): ArisCoreState =
  when {
    !gatewayConnected -> ArisCoreState.Disconnected
    approvalPending -> ArisCoreState.AwaitingApproval
    microphoneListening -> ArisCoreState.Listening
    speechPlaying -> ArisCoreState.Speaking
    toolExecuting -> ArisCoreState.Executing
    agentRunning -> ArisCoreState.Thinking
    else -> ArisCoreState.Ready
  }

@Composable
internal fun ArisIntelligenceCore(
  state: ArisCoreState,
  modifier: Modifier = Modifier,
) {
  val animationsEnabled = rememberArisCoreAnimationsEnabled()
  var timeSeconds by remember { mutableDoubleStateOf(0.0) }

  LaunchedEffect(animationsEnabled, state) {
    if (!animationsEnabled || state.motionScale == 0f) {
      timeSeconds = 0.0
      return@LaunchedEffect
    }

    var lastFrameNanos = Long.MIN_VALUE
    while (true) {
      withInfiniteAnimationFrameNanos { frameNanos ->
        if (lastFrameNanos == Long.MIN_VALUE || frameNanos - lastFrameNanos >= 33_000_000L) {
          lastFrameNanos = frameNanos
          timeSeconds = frameNanos / 1_000_000_000.0
        }
      }
    }
  }

  val stateLabel = stringResource(state.labelResource)
  val description = stringResource(R.string.aris_core_description, stateLabel)
  Canvas(
    modifier =
      modifier.semantics {
        contentDescription = description
        role = Role.Image
      },
  ) {
    drawArisCore(
      timeSeconds = timeSeconds,
      state = state,
    )
  }
}

@Composable
private fun rememberArisCoreAnimationsEnabled(): Boolean {
  val context = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
  var resumed by remember(lifecycle) {
    mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  var powerSaveMode by remember(powerManager) {
    mutableStateOf(powerManager?.isPowerSaveMode == true)
  }

  DisposableEffect(lifecycle) {
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> resumed = true
          Lifecycle.Event.ON_PAUSE -> resumed = false
          else -> Unit
        }
      }
    lifecycle.addObserver(observer)
    onDispose { lifecycle.removeObserver(observer) }
  }

  DisposableEffect(context, powerManager) {
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(
          context: Context?,
          intent: Intent?,
        ) {
          powerSaveMode = powerManager?.isPowerSaveMode == true
        }
      }
    ContextCompat.registerReceiver(
      context,
      receiver,
      IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    onDispose { context.unregisterReceiver(receiver) }
  }

  return rememberSystemAnimationsEnabled() && resumed && !powerSaveMode
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArisCore(
  timeSeconds: Double,
  state: ArisCoreState,
) {
  val phase = (timeSeconds * state.motionScale).toFloat()
  val center = Offset(size.width / 2f, size.height / 2f)
  val radius = size.minDimension * 0.29f
  val opacity = state.brightness
  val hue = (state.hueOffset + phase * 15f) % 360f
  val cyan = Color.hsv(hue, 0.76f, 1f)
  val violet = Color.hsv((hue + 66f) % 360f, 0.72f, 0.96f)
  val magenta = Color.hsv((hue + 132f) % 360f, 0.72f, 0.98f)
  val silver = Color(0xFFE9F7FF)

  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(cyan.copy(alpha = 0.28f * opacity), violet.copy(alpha = 0.05f * opacity), Color.Transparent),
        center = center,
        radius = radius * 1.72f,
      ),
    radius = radius * 1.72f,
    center = center,
  )

  for (ring in 0..2) {
    val ringPhase = phase * (if (ring == 1) -0.75f else 0.55f) + ring * 53f
    withTransform({
      rotate(ringPhase, pivot = center)
      if (ring == 1) scale(0.9f, 0.56f, pivot = center)
    }) {
      drawOval(
        brush =
          Brush.sweepGradient(
            colors =
              listOf(
                Color.Transparent,
                cyan.copy(alpha = 0.62f * opacity),
                silver.copy(alpha = 0.72f * opacity),
                violet.copy(alpha = 0.5f * opacity),
                Color.Transparent,
              ),
            center = center,
          ),
        topLeft = Offset(center.x - radius * 1.52f, center.y - radius * 0.43f),
        size = Size(radius * 3.04f, radius * 0.86f),
        style = Stroke(width = radius * 0.025f),
      )
    }
  }

  drawCircle(
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            silver.copy(alpha = 0.96f * opacity),
            cyan.copy(alpha = 0.9f * opacity),
            violet.copy(alpha = 0.8f * opacity),
            Color(0xFF090D1A).copy(alpha = 0.96f * opacity),
          ),
        center = Offset(center.x - radius * 0.28f, center.y - radius * 0.34f),
        radius = radius * 1.48f,
      ),
    radius = radius,
    center = center,
  )

  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(Color.Transparent, Color(0xFF030712).copy(alpha = 0.72f * opacity)),
        center = center,
        radius = radius,
      ),
    radius = radius,
    center = center,
    style = Stroke(width = radius * 0.085f),
  )

  val orbitingParticleCount = 48
  for (index in 0 until orbitingParticleCount) {
    val fraction = index.toFloat() / orbitingParticleCount
    val angle = fraction * (2f * PI.toFloat()) + phase * (if (index % 2 == 0) 0.28f else -0.2f)
    val orbitalRadius = radius * (1.14f + 0.2f * sin(angle * 2.4f + index))
    val particle = Offset(
      x = center.x + cos(angle) * orbitalRadius,
      y = center.y + sin(angle) * orbitalRadius * 0.72f,
    )
    val particleHue = (hue + index * 13f) % 360f
    val particleSize = radius * (0.012f + (index % 4) * 0.003f)
    drawCircle(
      color = Color.hsv(particleHue, 0.54f, 1f, alpha = (0.38f + (index % 3) * 0.18f) * opacity),
      radius = particleSize,
      center = particle,
    )
  }

  val energyPath =
    Path().apply {
      moveTo(center.x - radius * 0.68f, center.y + radius * 0.1f)
      cubicTo(
        center.x - radius * 0.12f,
        center.y - radius * 0.62f,
        center.x + radius * 0.14f,
        center.y + radius * 0.62f,
        center.x + radius * 0.7f,
        center.y - radius * 0.12f,
      )
    }
  drawPath(
    path = energyPath,
    brush = Brush.linearGradient(listOf(cyan.copy(alpha = 0.05f * opacity), silver.copy(alpha = 0.64f * opacity), magenta.copy(alpha = 0.08f * opacity))),
    style = Stroke(width = radius * 0.022f),
  )
}
