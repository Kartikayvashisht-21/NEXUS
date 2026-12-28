package ai.openclaw.app.ui

import ai.openclaw.app.NodeApp
import ai.openclaw.app.standalone.ArisChatException
import ai.openclaw.app.standalone.ArisDirectChat
import ai.openclaw.app.standalone.ArisTurn
import ai.openclaw.app.ui.design.ArisCoreState
import ai.openclaw.app.ui.design.ArisIntelligenceCore
import ai.openclaw.app.ui.design.ClawPrimaryButton
import android.app.Activity
import android.content.Intent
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

  fun send() {
    val prompt = draft.trim()
    if (pending != null || prompt.isBlank()) return
    if (key.isBlank()) { settings = true; return }
    error = null
    pending = prompt
    draft = ""
    scope.launch {
      try {
        val contextMemory = if (useSkill && skill.isNotBlank()) {
          "Selected user-authored skill:\n${skill.take(3000)}\nSaved memory:\n$memory"
        } else memory
        val first = ArisDirectChat.generate(key, model, history, prompt, contextMemory)
        val reply = if (review) {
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
        history = ArisDirectChat.boundedHistory(history + ArisTurn("user", prompt) + ArisTurn("model", reply))
        prefs.putString(historyName, ArisDirectChat.writeHistory(history))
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
        TextButton(enabled = pending == null, onClick = { settings = true }) { Text("Settings") }
        TextButton(enabled = pending == null, onClick = onGatewayMode) { Text("Gateway") }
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
      if (history.isEmpty() && pending == null) Text("Ask me anything. Your recent conversation stays encrypted on this device.")
      LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(history) { turn ->
          Column {
            Text(if (turn.role == "user") "You" else "ARIS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(turn.text, style = MaterialTheme.typography.bodyMedium)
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
        ClawPrimaryButton(text = "Send", onClick = { send() }, modifier = Modifier.weight(1f), enabled = pending == null && draft.isNotBlank())
      }
    }
  }
  if (settings) {
    var newKey by remember { mutableStateOf(key) }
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
          OutlinedTextField(newModel, { newModel = it.take(108) }, label = { Text("Gemini model") }, singleLine = true, isError = !ArisDirectChat.validModel(newModel.trim()))
          OutlinedTextField(newMemory, { newMemory = it.take(ArisDirectChat.maxMemory) }, label = { Text("Memory and preferences") }, minLines = 3, maxLines = 8)
          Text("Edit or delete memory here. Nothing is learned silently.")
          OutlinedTextField(newSkill, { newSkill = it.take(3000) }, label = { Text("Reusable skill instructions") }, minLines = 2, maxLines = 4)
          Text("Skills are instructions, not executable code. Review answer makes a second Gemini request and uses additional quota.")
        }
      },
      confirmButton = {
        TextButton(enabled = ArisDirectChat.validModel(newModel.trim()), onClick = {
          val saved = prefs.commitSecureStrings(mapOf(keyName to newKey.trim().ifBlank { null }, modelName to newModel.trim(), memoryName to newMemory, skillName to newSkill))
          if (saved) {
            key = newKey.trim()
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
}
