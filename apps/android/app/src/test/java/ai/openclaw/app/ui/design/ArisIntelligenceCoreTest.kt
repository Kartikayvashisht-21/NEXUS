package ai.openclaw.app.ui.design

import ai.openclaw.app.chat.ChatTurnOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

class ArisIntelligenceCoreTest {
  @Test
  fun toolIdentifiersAndRealTerminalsDriveTheCore() {
    fun state(
      tool: String? = null,
      result: ChatTurnOutcome? = null,
      running: Boolean = false,
    ) = resolveArisCoreState(true, false, false, false, tool, running, result)

    assertEquals(ArisCoreState.Researching, state("web_search"))
    assertEquals(ArisCoreState.Researching, state("web_fetch"))
    assertEquals(ArisCoreState.Coding, state("apply_patch"))
    assertEquals(ArisCoreState.Recalling, state("memory_get"))
    assertEquals(ArisCoreState.Creating, state("image_generate"))
    assertEquals(ArisCoreState.Planning, state("update_plan"))
    assertEquals(ArisCoreState.Executing, state("unknown"))
    assertEquals(ArisCoreState.Success, state(result = ChatTurnOutcome.ReplyReceived))
    assertEquals(ArisCoreState.Failure, state(result = ChatTurnOutcome.Failed))
    assertEquals(ArisCoreState.Thinking, state(result = ChatTurnOutcome.ReplyReceived, running = true))
    assertEquals(ArisCoreState.Ready, state())
  }

  @Test
  fun disconnectedGatewayNeverShowsAnActiveCoreState() {
    val state =
      resolveArisCoreState(
        gatewayConnected = false,
        approvalPending = true,
        microphoneListening = true,
        speechPlaying = true,
        activeTool = "exec",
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
        activeTool = "exec",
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
        activeTool = "exec",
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
        activeTool = "exec",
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
        activeTool = "exec",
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
        activeTool = null,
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
        activeTool = null,
        agentRunning = false,
      ),
    )
  }
}
