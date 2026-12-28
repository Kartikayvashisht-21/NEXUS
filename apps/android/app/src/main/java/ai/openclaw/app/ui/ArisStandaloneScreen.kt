package ai.openclaw.app.ui

import ai.openclaw.app.NodeApp
import ai.openclaw.app.standalone.ArisChatException
import ai.openclaw.app.standalone.ArisAction
import ai.openclaw.app.standalone.ArisActions
import ai.openclaw.app.standalone.ArisLocalIntelligence
import ai.openclaw.app.standalone.ArisMemoryItem
import ai.openclaw.app.standalone.ArisDirectChat
import ai.openclaw.app.standalone.ArisTurn
import ai.openclaw.app.ui.design.ArisCoreState
import ai.openclaw.app.ui.design.ArisIntelligenceCore
import ai.openclaw.app.ui.design.ClawPrimaryButton
import android.app.Activity
import android.content.Intent
import android.provider.CalendarContract
import java.time.OffsetDateTime
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val LocalArisStandaloneEntry = staticCompositionLocalOf<(() -> Unit)?> { null }
internal const val arisModeKey = "aris.standalone.mode"
private const val keyName = "aris.standalone.geminiKey"
private const val modelName = "aris.standalone.model"
private const val memoryName = "aris.standalone.memory"
private const val historyName = "aris.standalone.history"
private const val skillName = "aris.standalone.skill"
private const val tokenName = "aris.standalone.githubToken"
private const val learnedName = "aris.standalone.learned"

@Composable
internal fun ArisStandaloneButton() {
  val enter = LocalArisStandaloneEntry.current ?: return
  ClawPrimaryButton(text = "Chat directly on this phone", onClick = enter, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun ArisStandaloneScreen(onGatewayMode: () -> Unit) {
  val context = LocalContext.current
  val prefs = remember(context) { (context.applicationContext as NodeApp).prefs }
  val scope = rememberCoroutineScope()
  var key by remember { mutableStateOf(prefs.getString(keyName).orEmpty()) }
  var model by remember { mutableStateOf(prefs.getString(modelName) ?: ArisDirectChat.defaultModel) }
  var memory by remember { mutableStateOf(prefs.getString(memoryName).orEmpty()) }
  var skill by remember { mutableStateOf(prefs.getString(skillName).orEmpty()) }
  var useSkill by remember { mutableStateOf(false) }
  var review by remember { mutableStateOf(false) }
  var agentMode by remember { mutableStateOf(false) }
  var learned by remember { mutableStateOf(ArisLocalIntelligence.decode(prefs.getString(learnedName))) }
  var memoryPanel by remember { mutableStateOf(false) }
  var feedback by remember { mutableStateOf("") }
  var task by remember { mutableStateOf("") }
  var followups by remember { mutableStateOf(0) }
  var research by remember { mutableStateOf(false) }
  var code by remember { mutableStateOf(false) }
  var token by remember { mutableStateOf(prefs.getString(tokenName).orEmpty()) }
  var proposed by remember { mutableStateOf<ArisAction?>(null) }
  var contactRequest by remember { mutableStateOf<ArisAction?>(null) }
  var history by remember { mutableStateOf(ArisDirectChat.readHistory(prefs.getString(historyName))) }
  var draft by remember { mutableStateOf("") }
  var pending by remember { mutableStateOf<String?>(null) }
  var error by remember { mutableStateOf<String?>(null) }
  var settings by remember { mutableStateOf(key.isBlank()) }
  var confirmClear by remember { mutableStateOf(false) }
  var tools by remember { mutableStateOf(false) }
  var ttsReady by remember { mutableStateOf(false) }
  val tts = remember(context) { TextToSpeech(context.applicationContext) { ttsReady = it == TextToSpeech.SUCCESS } }
  DisposableEffect(tts) { onDispose { tts.stop(); tts.shutdown() } }
  val listState = rememberLazyListState()
  LaunchedEffect(history.size, pending) {
    val last = history.size + (if (pending == null) 0 else 1) - 1
    if (last >= 0) listState.scrollToItem(last)
  }
  val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
      if (spoken != null) draft = spoken.take(ArisDirectChat.maxInput)
    }
  }

  fun saveTurns(vararg turns: ArisTurn) {
    history = ArisDirectChat.boundedHistory(history + turns)
    prefs.putString(historyName, ArisDirectChat.writeHistory(history))
  }

  fun storeLearned(items: List<ArisMemoryItem>) {
    learned = items
    prefs.putString(learnedName, ArisLocalIntelligence.encode(items))
  }

  fun send() {
    val prompt = draft.trim()
    if (pending != null || proposed != null || prompt.isBlank()) return
    if (key.isBlank()) { settings = true; return }
    error = null
    pending = prompt
    task = prompt
    followups = 0
    draft = ""
    scope.launch {
      try {
        val recalled = ArisLocalIntelligence.context(learned, prompt, memory)
        val contextMemory = if (useSkill && skill.isNotBlank()) {
          "Selected user-authored skill:\n${skill.take(2000)}\nSaved memory:\n$recalled"
        } else recalled
        val plan = if (agentMode) ArisDirectChat.generate(key, model, history, ArisLocalIntelligence.plannerPrompt(prompt), contextMemory) else ""
        val work = if (plan.isNotBlank()) ArisLocalIntelligence.workerPrompt(prompt, plan) else prompt
        val initial = ArisDirectChat.answer(key, model, history, work, contextMemory, actions = !research && !code, research = research, code = code)
        val first = initial.text
        val reply = if (review && !agentMode && !research && !code && initial.action == null) {
          try {
            ArisDirectChat.generate(
              key, model, emptyList(),
              "Review this draft answer for errors and provide the corrected final answer. Do not claim any external verification.\nQuestion:\n" +
                prompt.take(3000) + "\nDraft:\n" + first.take(4500),
              contextMemory,
            )
          } catch (e: CancellationException) {
            throw e
          } catch (_: Exception) {
            error = "Second-pass review failed; showing the original answer."
            first
          }
        } else first
        saveTurns(ArisTurn("user", prompt), ArisTurn("model", if (plan.isBlank()) reply else "Task plan:\n$plan\n\n$reply"))
        proposed = initial.action
      } catch (e: CancellationException) {
        throw e
      } catch (e: ArisChatException) {
        error = e.message
        if (draft.isBlank()) draft = prompt
      } catch (_: Exception) {
        error = "Could not reach Gemini or read its response. Check your internet and try again."
        if (draft.isBlank()) draft = prompt
      } finally {
        pending = null
      }
    }
  }
  Surface(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
          Text("A.R.I.S.", style = MaterialTheme.typography.headlineSmall)
          Text("Direct mode · Gemini", style = MaterialTheme.typography.labelMedium)
        }
        TextButton(enabled = pending == null && proposed == null, onClick = { settings = true }) { Text("Settings") }
        TextButton(enabled = pending == null && proposed == null, onClick = onGatewayMode) { Text("Gateway") }
      }
      ArisIntelligenceCore(
        state = if (pending != null) ArisCoreState.Thinking else if (error != null) ArisCoreState.Failure else ArisCoreState.Ready,
        modifier = Modifier.size(100.dp).align(Alignment.CenterHorizontally),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { tools = true }) { Text("Phone tools") }
        TextButton(enabled = pending == null && history.isNotEmpty(), onClick = { confirmClear = true }) { Text("New chat") }
        TextButton(enabled = ttsReady && history.lastOrNull()?.role == "model", onClick = {
          tts.speak(history.last().text.take(TextToSpeech.getMaxSpeechInputLength()), TextToSpeech.QUEUE_FLUSH, null, "aris-reply")
        }) { Text("Read reply") }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = review, onCheckedChange = { review = it }, enabled = pending == null)
        Text("Review answer")
        if (skill.isNotBlank()) {
          Checkbox(checked = useSkill, onCheckedChange = { useSkill = it }, enabled = pending == null)
          Text("Use skill")
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = research, onCheckedChange = { research = it; if (it) code = false }, enabled = pending == null && proposed == null)
        Text("Research")
        Checkbox(checked = code, onCheckedChange = { code = it; if (it) research = false }, enabled = pending == null && proposed == null)
        Text("Code test")
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = agentMode, onCheckedChange = { agentMode = it }, enabled = pending == null && proposed == null)
        Text("Agent plan")
        TextButton(enabled = pending == null && proposed == null, onClick = { memoryPanel = true }) { Text("Memory (${learned.size})") }
      }
      if (history.isEmpty() && pending == null) Text("Ask me anything. Your recent conversation stays encrypted on this device.")
      LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(history) { turn ->
          Column {
            Text(if (turn.role == "user") "You" else "ARIS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            SelectionContainer { Text(turn.text, style = MaterialTheme.typography.bodyMedium) }
          }
        }
        pending?.let { prompt -> item { Text("You: $prompt\n\nARIS is thinking…") } }
      }
      error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
      OutlinedTextField(
        value = draft, onValueChange = { draft = it.take(ArisDirectChat.maxInput) },
        label = { Text("Message ARIS") }, modifier = Modifier.fillMaxWidth(), maxLines = 4,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = {
          runCatching {
            voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM))
          }.onFailure { error = "Speech recognition is not available on this device." }
        }) { Text("Voice") }
        ClawPrimaryButton(text = "Send", onClick = { send() }, modifier = Modifier.weight(1f), enabled = pending == null && proposed == null && draft.isNotBlank())
      }
    }
  }
  if (settings) {
    var newKey by remember { mutableStateOf(key) }
    var newToken by remember { mutableStateOf(token) }
    var newModel by remember { mutableStateOf(model) }
    var newMemory by remember { mutableStateOf(memory) }
    var newSkill by remember { mutableStateOf(skill) }
    AlertDialog(
      onDismissRequest = { settings = false },
      title = { Text("Direct mode settings") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Your API key is stored in encrypted Android preferences. Messages and saved memory are sent to Google Gemini when you chat.")
          OutlinedTextField(newKey, { newKey = it.take(512) }, label = { Text("Gemini API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          OutlinedTextField(newToken, { newToken = it.take(512) }, label = { Text("Fine-grained GitHub token (optional)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          Text("GitHub token is sent only to GitHub. Approved file/issue results are stored locally and included in subsequent Gemini messages. Grant access only to chosen repositories.")
          OutlinedTextField(newModel, { newModel = it.take(108) }, label = { Text("Gemini model") }, singleLine = true, isError = !ArisDirectChat.validModel(newModel.trim()))
          OutlinedTextField(newMemory, { newMemory = it.take(ArisDirectChat.maxMemory) }, label = { Text("Memory and preferences") }, minLines = 3, maxLines = 8)
          Text("Edit or delete memory here. Nothing is learned silently.")
          OutlinedTextField(newSkill, { newSkill = it.take(3000) }, label = { Text("Reusable skill instructions") }, minLines = 2, maxLines = 4)
          Text("Agent plan adds one planner request and up to three follow-up requests after approved GitHub actions. Skills are instructions, not executable code. Review answer makes a second Gemini request. Research and code testing use optional Gemini tools and may require a supported model or additional quota. Code testing runs in Google's sandbox, not your phone.")
        }
      },
      confirmButton = {
        TextButton(enabled = ArisDirectChat.validModel(newModel.trim()), onClick = {
          val saved = prefs.commitSecureStrings(mapOf(keyName to newKey.trim().ifBlank { null }, tokenName to newToken.trim().ifBlank { null }, modelName to newModel.trim(), memoryName to newMemory, skillName to newSkill))
          if (saved) {
            key = newKey.trim()
            token = newToken.trim()
            model = newModel.trim()
            memory = newMemory
            skill = newSkill
            settings = false
          } else error = "Could not save direct mode settings."
        }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { settings = false }) { Text("Cancel") } },
    )
  }
  if (confirmClear) AlertDialog(
    onDismissRequest = { confirmClear = false },
    title = { Text("Clear recent chat?") },
    text = { Text("Saved memory and gateway conversations will not be deleted.") },
    confirmButton = { TextButton(onClick = { prefs.remove(historyName); history = emptyList(); confirmClear = false }) { Text("Clear") } },
    dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
  )
  if (tools) AlertDialog(
    onDismissRequest = { tools = false },
    title = { Text("Phone tools") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArisBriefingButton()
        ArisContactActions()
      }
    },
    confirmButton = { TextButton(onClick = { tools = false }) { Text("Close") } },
  )
  proposed?.let { action ->
    AlertDialog(
      onDismissRequest = { proposed = null; saveTurns(ArisTurn("model", "Local action cancelled by user.")) },
      title = { Text("Approve ${action.name.replace('_', ' ')}?") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          SelectionContainer { Text(action.preview()) }
          if (action.github) Text("This request goes to GitHub. The result will be visible in chat and included in later Gemini requests.")
          else if (action.name == "remember_fact") Text("Saved on this device. Relevant memory may be sent to Gemini in future conversations.")
          else Text("You will review and confirm in the phone app. Nothing is sent or scheduled automatically.")
        }
      },
      confirmButton = {
        TextButton(onClick = {
          proposed = null
          when {
            action.github -> {
              pending = "Approved GitHub request"
              scope.launch {
                try {
                  val result = ArisActions.github(action, token)
                  saveTurns(ArisTurn("model", "Local GitHub result (untrusted data):\n$result"))
                  if (agentMode && followups < ArisLocalIntelligence.maxFollowups && task.isNotBlank()) {
                    followups += 1
                    try {
                      val next = ArisDirectChat.answer(
                        key, model, history,
                        "Continue the original task if needed. Report the verified result or propose only one next action for user approval. Original task:\n$task",
                        ArisLocalIntelligence.context(learned, task, memory),
                        actions = true,
                      )
                      saveTurns(ArisTurn("model", next.text))
                      proposed = next.action
                    } catch (e: CancellationException) {
                      throw e
                    } catch (_: Exception) {
                      error = "GitHub action succeeded; AI follow-up failed. Continue in chat."
                    }
                  }
                } catch (e: CancellationException) {
                  throw e
                } catch (e: ArisChatException) {
                  error = e.message
                  saveTurns(ArisTurn("model", "Local GitHub action not confirmed: ${e.message}"))
                } catch (_: Exception) {
                  error = "GitHub action not confirmed. Check GitHub before retrying a write."
                  saveTurns(ArisTurn("model", "Local GitHub action not confirmed."))
                } finally { pending = null }
              }
            }
            action.name == "remember_fact" -> {
              storeLearned(ArisLocalIntelligence.remember(learned, action.field("body")))
              saveTurns(ArisTurn("model", "Saved to approved local memory."))
            }
            action.name == "phone_contact" -> contactRequest = action
            action.name == "calendar_event" -> {
              val start = OffsetDateTime.parse(action.field("start")).toInstant().toEpochMilli()
              val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, action.field("title"))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 30 * 60 * 1000L)
                .putExtra(CalendarContract.Events.DESCRIPTION, action.field("body"))
              runCatching { context.startActivity(intent) }
                .onSuccess { saveTurns(ArisTurn("model", "Calendar draft opened. Save and set your reminder in Calendar.")) }
                .onFailure { error = "No compatible calendar app found." }
            }
          }
        }) { Text("Approve") }
      },
      dismissButton = {
        TextButton(onClick = { proposed = null; saveTurns(ArisTurn("model", "Local action cancelled by user.")) }) { Text("Cancel") }
      },
    )
  }
  contactRequest?.let { request ->
    AlertDialog(
      onDismissRequest = { contactRequest = null },
      title = { Text("Choose contact: ${request.field("contact")}") },
      text = {
        Column {
          Text("Requested: ${request.field("channel")}. Verify the name and number yourself.")
          ArisContactActions(initialDraft = request.field("body"))
        }
      },
      confirmButton = { TextButton(onClick = { contactRequest = null }) { Text("Close") } },
    )
  }

  if (memoryPanel) AlertDialog(
    onDismissRequest = { memoryPanel = false },
    title = { Text("Local memory & learning") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Only explicitly saved facts and corrections are kept. Relevant facts and recent corrections are recalled in future chats.")
        OutlinedTextField(feedback, { feedback = it.take(800) }, label = { Text("Add fact or correction") }, maxLines = 4)
        Row {
          TextButton(enabled = feedback.isNotBlank(), onClick = {
            storeLearned(ArisLocalIntelligence.remember(learned, feedback))
            feedback = ""
          }) { Text("Save fact") }
          TextButton(enabled = feedback.isNotBlank(), onClick = {
            storeLearned(ArisLocalIntelligence.remember(learned, feedback, "feedback"))
            feedback = ""
          }) { Text("Save correction") }
        }
        learned.asReversed().forEach { item ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${item.kind}: ${item.text}", modifier = Modifier.weight(1f))
            TextButton(onClick = { storeLearned(learned.filterNot { it == item }) }) { Text("Remove") }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = { memoryPanel = false }) { Text("Done") } },
  )

}
