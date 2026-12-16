package ai.openclaw.app.ui.design

import org.junit.Assert.assertEquals
import org.junit.Test

class ArisIntelligenceCoreTest {
  @Test
  fun disconnectedGatewayNeverShowsAnActiveCoreState() {
    val state =
      resolveArisCoreState(
        gatewayConnected = false,
        approvalPending = true,
        microphoneListening = true,
        speechPlaying = true,
        toolExecuting = true,
        agentRunning = true,
      )

    assertEquals(ArisCoreState.Disconnected, state)
  }

  @Test
  fun coreReflectsTheHighestPriorityLiveActivity() {
    assertEquals(
      ArisCoreState.AwaitingApproval,
      resolveArisCoreState(
        gatewayConnected = true,
        approvalPending = true,
        microphoneListening = true,
        speechPlaying = true,
        toolExecuting = true,
        agentRunning = true,
      ),
    )
    assertEquals(
      ArisCoreState.Listening,
      resolveArisCoreState(
        gatewayConnected = true,
        approvalPending = false,
        microphoneListening = true,
        speechPlaying = true,
        toolExecuting = true,
        agentRunning = true,
      ),
    )
    assertEquals(
      ArisCoreState.Speaking,
      resolveArisCoreState(
        gatewayConnected = true,
        approvalPending = false,
        microphoneListening = false,
        speechPlaying = true,
        toolExecuting = true,
        agentRunning = true,
      ),
    )
    assertEquals(
      ArisCoreState.Executing,
      resolveArisCoreState(
        gatewayConnected = true,
        approvalPending = false,
        microphoneListening = false,
        speechPlaying = false,
        toolExecuting = true,
        agentRunning = true,
      ),
    )
    assertEquals(
      ArisCoreState.Thinking,
      resolveArisCoreState(
        gatewayConnected = true,
        approvalPending = false,
        microphoneListening = false,
        speechPlaying = false,
        toolExecuting = false,
        agentRunning = true,
      ),
    )
    assertEquals(
      ArisCoreState.Ready,
      resolveArisCoreState(
        gatewayConnected = true,
        approvalPending = false,
        microphoneListening = false,
        speechPlaying = false,
        toolExecuting = false,
        agentRunning = false,
      ),
    )
  }
}
