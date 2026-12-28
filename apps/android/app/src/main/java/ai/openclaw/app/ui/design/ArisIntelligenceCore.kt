package ai.openclaw.app.ui.design

import ai.openclaw.app.R
import ai.openclaw.app.chat.ChatTurnOutcome
import ai.openclaw.app.ui.chat.CompletedToolKind
import ai.openclaw.app.ui.chat.completedToolKind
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
  Ready(R.string.aris_state_ready, 0.36f, 188f, 0.92f),
  AwaitingApproval(R.string.aris_state_awaiting_approval, 0.74f, 35f, 1f),
  Listening(R.string.aris_state_listening, 0.72f, 305f, 1f),
  Thinking(R.string.aris_state_thinking, 1f, 186f, 1f),
  Researching(R.string.aris_state_researching, 0.94f, 194f, 1f),
  Coding(R.string.aris_state_coding, 1.02f, 219f, 1f),
  Planning(R.string.aris_state_planning, 0.78f, 49f, 1f),
  Creating(R.string.aris_state_creating, 0.94f, 277f, 1f),
  Recalling(R.string.aris_state_recalling, 0.66f, 247f, 1f),
  Executing(R.string.aris_state_executing, 1.12f, 172f, 1f),
  Speaking(R.string.aris_state_speaking, 0.88f, 321f, 1f),
  Success(R.string.aris_state_success, 0.55f, 143f, 1f),
  Failure(R.string.aris_state_failure, 0.42f, 355f, 1f),
  Disconnected(R.string.aris_state_disconnected, 0f, 206f, 0.34f),
}

internal fun resolveArisCoreState(
  gatewayConnected: Boolean,
  approvalPending: Boolean,
  microphoneListening: Boolean,
  speechPlaying: Boolean,
  activeTool: String?,
  agentRunning: Boolean,
  outcome: ChatTurnOutcome? = null,
): ArisCoreState =
  when {
    !gatewayConnected -> ArisCoreState.Disconnected
    approvalPending -> ArisCoreState.AwaitingApproval
    microphoneListening -> ArisCoreState.Listening
    speechPlaying -> ArisCoreState.Speaking
    activeTool != null -> arisToolState(activeTool)
    agentRunning -> ArisCoreState.Thinking
    outcome == ChatTurnOutcome.Failed -> ArisCoreState.Failure
    outcome == ChatTurnOutcome.ReplyReceived -> ArisCoreState.Success
    else -> ArisCoreState.Ready
  }

// Use the Gateway tool identifier only. Never infer activity from chat content or tool arguments.
private fun arisToolState(name: String): ArisCoreState =
  when (name.trim().lowercase()) {
    "web_search", "browser" -> ArisCoreState.Researching
    "memory_search", "memory_get" -> ArisCoreState.Recalling
    "update_plan", "plan" -> ArisCoreState.Planning
    "image_generate", "image_gen", "music_generate", "video_generate" -> ArisCoreState.Creating
    "code_execution", "coding_agent", "codebase_search" -> ArisCoreState.Coding
    else ->
      when (completedToolKind(name)) {
        CompletedToolKind.Fetch -> ArisCoreState.Researching
        CompletedToolKind.Edit -> ArisCoreState.Coding
        else -> ArisCoreState.Executing
      }
  }

@Composable
internal fun ArisIntelligenceCore(
  state: ArisCoreState,
  modifier: Modifier = Modifier,
  style: String = "Neural",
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
      style = style,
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
      ContextCompat.RECEIVER_EXPORTED,
    )
    onDispose { context.unregisterReceiver(receiver) }
  }

  return rememberSystemAnimationsEnabled() && resumed && !powerSaveMode
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArisCore(
  style: String,
  timeSeconds: Double,
  state: ArisCoreState,
) {
  val t = (timeSeconds * state.motionScale % (PI * 200)).toFloat()
  val r = size.minDimension * .345f
  if (r <= 0f) return
  val c = center
  val light = Color.hsv(state.hueOffset, .66f, 1f)
  val blue = Color.hsv((state.hueOffset + 41f) % 360f, .92f, 1f)
  val a = state.brightness
  val tau = (2 * PI).toFloat()
  val breath = .98f + .036f * sin(3f * t)
  drawCircle(Brush.radialGradient(listOf(light.copy(alpha = .52f * a), blue.copy(alpha = .23f * a), Color.Transparent), c, 1.44f * r), 1.44f * r)
  if (style != "Neural") {
    val radius = r * 1.17f * breath
    val violet = Color(0xFFB194FF)
    drawCircle(Brush.radialGradient(listOf(blue, Color(0xFF101638), Color(0xFF030819)), c, radius), radius)
    if (style == "Quantum") {
      repeat(5) { j ->
        val rr = radius * (.48f + j * .118f)
        drawArc(if (j % 2 == 0) light else violet, t * (if (j % 2 == 0) 58f else -42f) + j * 72f, 234f, false,
          c - Offset(rr, rr), Size(rr * 2, rr * 2), style = Stroke(r * .019f))
      }
    } else {
      val cloud = style == "Nebula"
      val points = style == "Stardust"
      val plasma = style == "Plasma"
      val path = Path()
      repeat(if (cloud) 35 else 23) { j ->
        path.reset()
        val u = j / (if (cloud) 34f else 22f)
        val hue = androidx.compose.ui.graphics.lerp(light, violet, u)
        for (k in 0..72) {
          val x = k / 36f - 1f
          val envelope = kotlin.math.sqrt((1f - x * x).coerceAtLeast(0f))
          val y = envelope * (.46f * sin(x * 3.6f + t * 1.6f + u * 2.1f) +
            (u - .5f) * .66f + (if (plasma) .13f * sin(32f * x + 4f * t + j) else .06f * cos(x * 7f - t)))
          val point = c + Offset(x, y) * radius
          if (points) {
            if ((k + j) % 2 == 0) drawCircle(hue, radius * (.006f + .004f * sin(t * 3f + k + j)), point)
          } else if (k == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        if (!points) drawPath(path, hue, alpha = if (cloud) .084f else .48f, style = Stroke(radius * if (cloud) .12f else .009f))
      }
    }
    drawCircle(Brush.sweepGradient(listOf(light, violet, Color.White, blue, light), c), radius, style = Stroke(r * .015f))
    drawArc(Color.White, 208f, 58f, false, c - Offset(radius, radius) * .94f, Size(radius * 1.88f, radius * 1.88f), alpha = .52f, style = Stroke(r * .015f))
    return
  }
  val ticks = if (r < 60f) 24 else 120
  repeat(ticks) { i ->
    val angle = tau * i / ticks + .12f * t
    val unit = Offset(cos(angle), sin(angle))
    val major = i % 5 == 0
    drawLine(light.copy(alpha = a * if (major) .82f else .32f), c + unit * (r * 1.29f),
      c + unit * (r * if (major) 1.38f else 1.32f), r * .007f)
  }
  repeat(3) { i ->
    val sizeR = r * (1.13f + i * .045f)
    drawArc(if (i == 1) blue else light, 120f * i + t * (if (i == 1) -41f else 26f),
      64f + 21f * sin(t + i), false, c - Offset(sizeR, sizeR), Size(sizeR * 2, sizeR * 2),
      alpha = .84f * a, style = Stroke(r * .013f))
  }
  // Project a rippling spherical lattice, rotating the meridians around two axes.
  val bands = if (r < 60f) 6 else 32
  val samples = if (r < 60f) 16 else 72
  val tilt = .47f + .29f * sin(t * .6f)
  val ct = cos(tilt)
  val st = sin(tilt)
  val path = Path()
  repeat(bands) { j ->
    path.reset()
    val longitude = tau * j / bands + .56f * t
    for (k in 0..samples) {
      val lat = (k.toFloat() / samples - .5f) * tau * .5f
      val twist = longitude + .62f * sin(3f * lat + 1.2f * t)
      val wave = breath + .07f * sin(5f * twist + lat * 6f - t * 3f)
      val x = cos(lat) * cos(twist) * wave
      val z = cos(lat) * sin(twist) * wave
      val y = sin(lat) * wave
      val depth = z * ct + y * st
      val perspective = r / (1f - .15f * depth)
      val point = c + Offset(x, y * ct - z * st) * perspective
      if (k == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
      if (k % 4 == 2 && depth > 0f) {
        drawCircle(light, r * (.006f + .009f * depth), point, alpha = a * .86f)
      }
    }
    drawPath(path, if (j % 3 == 0) light else blue, alpha = a * (.28f + .18f * cos(longitude)), style = Stroke(r * .008f))
  }
  val pulse = r * (.26f + .04f * sin(t * 5f))
  drawCircle(Brush.radialGradient(listOf(Color.White, light, blue.copy(alpha = .4f), Color.Transparent), c, pulse), pulse, alpha = a)
}
