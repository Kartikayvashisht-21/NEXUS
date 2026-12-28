package ai.openclaw.app.ui

import ai.openclaw.app.NodeApp
import ai.openclaw.app.standalone.ArisImages
import androidx.compose.material.icons.filled.Image
import ai.openclaw.app.standalone.arisDisplay
import ai.openclaw.app.standalone.arisRoute
import ai.openclaw.app.standalone.routedAnswer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import ai.openclaw.app.standalone.ArisChatException
import ai.openclaw.app.standalone.ArisAction
import ai.openclaw.app.standalone.ArisActions
import ai.openclaw.app.standalone.ArisLocalIntelligence
import ai.openclaw.app.standalone.ArisMemoryItem
import ai.openclaw.app.standalone.ArisDirectChat
import ai.openclaw.app.standalone.ArisTurn
import ai.openclaw.app.standalone.ArisGroq
import ai.openclaw.app.ui.design.ArisCoreState
import ai.openclaw.app.ui.design.ArisIntelligenceCore
import ai.openclaw.app.ui.design.ClawPrimaryButton
import android.Manifest
import android.content.pm.PackageManager
import android.app.Activity
import android.content.Intent
import android.provider.CalendarContract
import java.time.OffsetDateTime
import android.speech.RecognizerIntent
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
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
import androidx.compose.runtime.rememberUpdatedState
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
internal const val keyName = "aris.standalone.geminiKey"
internal const val groqKeyName = "aris.standalone.groqKey"
internal const val providerName = "aris.standalone.provider"
internal const val modelName = "aris.standalone.model"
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
  var routerKey by remember { mutableStateOf(prefs.getString("aris.router").orEmpty()) }
  var fallback by remember { mutableStateOf(prefs.getString("aris.fallback") == "true") }
  var theme by remember { mutableStateOf(prefs.getString("aris.theme") ?: "Midnight") }
  var orb by remember { mutableStateOf(prefs.getString("aris.orb") ?: "Liquid") }
  var switched by remember { mutableStateOf("") }
  var key by remember { mutableStateOf(prefs.getString(keyName).orEmpty()) }
  var groqKey by remember { mutableStateOf(prefs.getString(groqKeyName).orEmpty()) }
  var provider by remember { mutableStateOf(prefs.getString(providerName) ?: "Gemini") }
  val keys = mapOf("Gemini" to key, "Groq" to groqKey, "OpenRouter" to routerKey)
  val activeKey = keys[provider].orEmpty()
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
  var settings by remember { mutableStateOf(activeKey.isBlank()) }
  var confirmClear by remember { mutableStateOf(false) }
  var creating by remember { mutableStateOf(false) }
  var tools by remember { mutableStateOf(false) }
  var options by remember { mutableStateOf(false) }
  val voiceState = remember { mutableStateOf<ArisVoiceConversation?>(null) }
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val listState = rememberLazyListState()
  LaunchedEffect(history.lastOrNull(), pending) {
    val last = history.size + (if (pending == null) 0 else 1) - 1
    if (last >= 0) listState.scrollToItem(last)
  }
  val dictation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
      if (spoken != null) draft = spoken.take(ArisDirectChat.maxInput)
    }
  }

  fun saveTurns(vararg turns: ArisTurn) {
    val previous = history
    history = ArisDirectChat.boundedHistory(history + turns)
    val retained = history.mapNotNull { it.imageId }.toSet()
    previous.mapNotNull { it.imageId }.filterNot { it in retained }.forEach { ArisImages.file(context, it).delete() }
    prefs.putString(historyName, ArisDirectChat.writeHistory(history))
  }

  fun storeLearned(items: List<ArisMemoryItem>) {
    learned = items
    prefs.putString(learnedName, ArisLocalIntelligence.encode(items))
  }

  suspend fun request(turns: List<ArisTurn>, prompt: String, contextMemory: String, actions: Boolean = false, research: Boolean = false, code: Boolean = false) =
    routedAnswer(arisRoute(provider, fallback, keys, research || code), { switched = it }) { target ->
      if (target == "Gemini") ArisDirectChat.answer(key, model, turns, prompt, contextMemory, actions, research, code)
      else ArisGroq.answer(keys.getValue(target), turns, prompt, contextMemory, actions, research, code, router = target == "OpenRouter")
    }

  fun send(message: String = draft) {
    val prompt = message.trim().take(ArisDirectChat.maxInput)
    if (pending != null || proposed != null || prompt.isBlank()) return
    val image = ArisImages.parse(prompt)
    if (image != null) {
      val account = prefs.getString(ArisImages.accountKey).orEmpty()
      val token = prefs.getString(ArisImages.tokenKey).orEmpty()
      if (!ArisImages.validAccount(account) || token.isBlank()) {
        voiceState.value?.stop()
        draft = prompt
        error = "Add Cloudflare details under Images, then send again."
        settings = true
        return
      }
      error = null
      creating = true
      pending = prompt
      draft = ""
      scope.launch {
        try {
          val id = ArisImages.generate(context, account, token, image, prefs.getString(ArisImages.lookKey).orEmpty())
          val caption = if (image.selfie) "ARIS · AI selfie" else "AI-generated image"
          saveTurns(ArisTurn("user", prompt), ArisTurn("model", caption, id))
          if (voiceState.value?.active == true) voiceState.value?.say("Your image is ready.")
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          voiceState.value?.stop()
          error = (e as? ArisChatException)?.message ?: "Image generation failed. Check your connection and Cloudflare settings."
          if (draft.isBlank()) draft = prompt
        } finally {
          pending = null
          creating = false
        }
      }
      return
    }
    if (arisRequestedWhatsApp(prompt)) {
      voiceState.value?.stop()
      val opened = arisOpenWhatsApp(context)
      saveTurns(ArisTurn("user", prompt), ArisTurn("model", if (opened) "WhatsApp opened." else "WhatsApp is not installed or could not be opened."))
      draft = ""
      return
    }
    if (activeKey.isBlank()) { voiceState.value?.stop(); settings = true; return }
    error = null
    switched = ""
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
        val plan = if (agentMode) request(history, ArisLocalIntelligence.plannerPrompt(prompt), contextMemory).text else ""
        val work = if (plan.isNotBlank()) ArisLocalIntelligence.workerPrompt(prompt, plan) else prompt
        val search = research && !code && !arisLocalActionPrompt(prompt)
        val initial = request(history, work, contextMemory, actions = !search && !code, research = search, code = code)
        val first = initial.text
        val reply = if (review && !agentMode && !search && !code && initial.action == null) {
          try {
            request(
              emptyList(),
              "Review this draft answer for errors and provide the corrected final answer. Do not claim any external verification.\nQuestion:\n" +
                prompt.take(3000) + "\nDraft:\n" + first.take(4500),
              contextMemory,
            ).text
          } catch (e: CancellationException) {
            throw e
          } catch (_: Exception) {
            error = "Second-pass review failed; showing the original answer."
            first
          }
        } else first
        saveTurns(ArisTurn("user", prompt), ArisTurn("model", if (plan.isBlank()) reply else "Task plan:\n$plan\n\n$reply"))
        proposed = initial.action
        if (voiceState.value?.active == true) {
          if (initial.action == null) voiceState.value?.say(reply)
          else {
            voiceState.value?.stop()
            voiceState.value?.say("I have prepared an action. Please review and approve it.", resume = false)
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: ArisChatException) {
        voiceState.value?.stop()
        error = e.message
        if (draft.isBlank()) draft = prompt
      } catch (_: Exception) {
        voiceState.value?.stop()
        error = "Could not reach the selected AI provider or read its response. Check your internet and try again."
        if (draft.isBlank()) draft = prompt
      } finally {
        pending = null
      }
    }
  }
  val currentVoiceInput = rememberUpdatedState<(String) -> Unit> { send(it) }
  val currentVoiceFailure = rememberUpdatedState<(String) -> Unit> { error = it }
  DisposableEffect(context, lifecycle) {
    val controller = ArisVoiceConversation(context, { currentVoiceInput.value(it) }, { currentVoiceFailure.value(it) })
    voiceState.value = controller
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) controller.stop()
    }
    lifecycle.addObserver(observer)
    onDispose {
      lifecycle.removeObserver(observer)
      controller.close()
      voiceState.value = null
    }
  }
  val voice = voiceState.value
  val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) voiceState.value?.start() else error = "Allow microphone permission for a voice conversation."
  }
  fun toggleTalk() {
    if (voice != null && (voice.active || voice.speaking)) { voice.stop(); return }
    if (activeKey.isBlank()) { settings = true; return }
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voice?.start()
    else micPermission.launch(Manifest.permission.RECORD_AUDIO)
  }
  MaterialTheme(colorScheme = arisColors(theme)) {
  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
          Text("ARIS", style = MaterialTheme.typography.titleLarge)
          Text(when {
            voice?.listening == true -> "Listening…"
            voice?.speaking == true -> "Speaking…"
            creating -> "Creating image…"
            pending != null -> "Working…"
            voice?.active == true -> "Voice conversation"
            switched.isNotBlank() -> "Switched to $switched"
            else -> provider
          }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { voice?.stop(); tools = true }, enabled = pending == null && proposed == null) { Text("Tools") }
        IconButton(onClick = { voice?.stop(); options = true }, enabled = pending == null && proposed == null) {
          Icon(Icons.Default.MoreVert, contentDescription = "Conversation settings")
        }
      }
      val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
      val small = LocalConfiguration.current.screenHeightDp < 530
      val diameter by animateDpAsState(
        when {
          keyboard || small -> 48.dp
          voice?.active == true || history.isEmpty() -> 214.dp
          else -> 148.dp
        }, label = "Orb size")
      Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        ArisIntelligenceCore(
          state = when {
            voice?.speaking == true -> ArisCoreState.Speaking
            voice?.listening == true -> ArisCoreState.Listening
            creating -> ArisCoreState.Creating
            pending != null -> ArisCoreState.Thinking
            proposed != null -> ArisCoreState.AwaitingApproval
            else -> ArisCoreState.Ready
          },
          modifier = Modifier.size(diameter).clickable(enabled = pending == null && proposed == null, onClickLabel = "Talk or interrupt") {
            if (voice != null && voice.speaking) voice.interrupt() else toggleTalk()
          },
          style = orb,
        )
      }
      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        state = listState,
      ) {
        if (history.isEmpty() && pending == null) item {
          Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Hey Kartikay", style = MaterialTheme.typography.headlineSmall)
            Text("Tap the orb to talk or type below.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        items(history) { turn ->
          val user = turn.role == "user"
          Box(Modifier.fillMaxWidth(), contentAlignment = if (user) Alignment.CenterEnd else Alignment.CenterStart) {
            Column(
              Modifier.widthIn(max = if (user) 300.dp else 640.dp)
                .then(if (user) Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)).padding(14.dp) else Modifier.padding(horizontal = 2.dp)),
            ) {
              if (!user) Text("ARIS", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
              turn.imageId?.let { imageId ->
                androidx.compose.runtime.key(imageId) { ArisImageCard(imageId, turn.text == "ARIS · AI selfie") }
              }
              SelectionContainer {
                Text(if (user) turn.text else arisDisplay(turn.text), style = MaterialTheme.typography.bodyLarge,
                  color = if (user) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground)
              }
            }
          }
        }
        pending?.let { prompt -> item {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(prompt, Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(18.dp)).padding(12.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(if (creating) "Creating with FLUX…" else "ARIS is working…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
          }
        } }
      }
      error?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, maxLines = 3) }
      val mode = listOfNotNull(
        "Research".takeIf { research }, "Code test".takeIf { code }, "Agent plan".takeIf { agentMode },
        "Review".takeIf { review }, "Skill".takeIf { useSkill && skill.isNotBlank() },
      ).joinToString(" · ")
      if (mode.isNotBlank()) TextButton(onClick = { voice?.stop(); options = true }, enabled = pending == null && proposed == null) { Text(mode) }
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OutlinedTextField(
          value = draft, onValueChange = { draft = it.take(ArisDirectChat.maxInput) },
          placeholder = { Text("Message ARIS") }, modifier = Modifier.weight(1f).heightIn(min = 54.dp), maxLines = 4,
          shape = RoundedCornerShape(24.dp),
          leadingIcon = {
            IconButton(onClick = { voice?.stop(); tools = true }, enabled = pending == null && proposed == null) {
              Icon(Icons.Default.Image, contentDescription = "Create image or selfie")
            }
          },
          trailingIcon = {
            IconButton(enabled = draft.isNotBlank() && pending == null && proposed == null && voice?.listening != true, onClick = { send() }) {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
            }
          },
        )
        Button(onClick = { toggleTalk() }, enabled = voice?.active == true || voice?.speaking == true || (pending == null && proposed == null)) {
          Icon(if (voice?.active == true || voice?.speaking == true) Icons.Default.Stop else Icons.Default.Mic, contentDescription = if (voice?.active == true) "Stop voice conversation" else "Start voice conversation")
        }
      }
    }
  }
  if (options) AlertDialog(
    onDismissRequest = { options = false },
    title = { Text("Conversation tools") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = research, onCheckedChange = { research = it; if (it) code = false }); Text("Web research") }
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = code, onCheckedChange = { code = it; if (it) research = false }); Text("Code test") }
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = agentMode, onCheckedChange = { agentMode = it }); Text("Agent plan") }
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = review, onCheckedChange = { review = it }); Text("Review answer") }
        if (skill.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = useSkill, onCheckedChange = { useSkill = it }); Text("Use skill") }
        TextButton(onClick = { options = false; memoryPanel = true }) { Text("Memory (${learned.size})") }
        TextButton(enabled = voice?.available == true && history.lastOrNull()?.role == "model", onClick = { options = false; voice?.say(history.last().text, resume = false) }) { Text("Read last answer") }
        TextButton(onClick = {
          options = false
          runCatching { dictation.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)) }
            .onFailure { error = "Speech recognition is not available on this device." }
        }) { Text("Dictate a message") }
        TextButton(enabled = history.isNotEmpty(), onClick = { options = false; confirmClear = true }) { Text("New chat") }
        TextButton(onClick = { options = false; settings = true }) { Text("Settings") }
        TextButton(onClick = { options = false; onGatewayMode() }) { Text("Switch to gateway") }
      }
    },
    confirmButton = { TextButton(onClick = { options = false }) { Text("Done") } },
  )
  if (settings) {
    var account by remember { mutableStateOf(prefs.getString(ArisImages.accountKey).orEmpty()) }
    var imageToken by remember { mutableStateOf(prefs.getString(ArisImages.tokenKey).orEmpty()) }
    var appearance by remember { mutableStateOf(prefs.getString(ArisImages.lookKey) ?: ArisImages.defaultLook) }
    var hasFace by remember { mutableStateOf(ArisImages.reference(context).isFile) }
    var newRouter by remember { mutableStateOf(routerKey) }
    var auto by remember { mutableStateOf(fallback) }
    var newTheme by remember { mutableStateOf(theme) }
    var newOrb by remember { mutableStateOf(orb) }
    var eleven by remember { mutableStateOf(prefs.getString(elevenKeyName).orEmpty()) }
    var voiceId by remember { mutableStateOf(prefs.getString(elevenVoiceName).orEmpty()) }
    var cloudVoice by remember { mutableStateOf(prefs.getString(elevenEnabled) == "true") }
    var newKey by remember { mutableStateOf(key) }
    var newGroq by remember { mutableStateOf(groqKey) }
    var newProvider by remember { mutableStateOf(provider) }
    var newToken by remember { mutableStateOf(token) }
    var newModel by remember { mutableStateOf(model) }
    var newMemory by remember { mutableStateOf(memory) }
    var newSkill by remember { mutableStateOf(skill) }
    AlertDialog(
      onDismissRequest = { settings = false },
      title = { Text("Direct mode settings") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Appearance", style = MaterialTheme.typography.titleMedium)
          ArisChoices(arisThemes, newTheme) { newTheme = it }
          ArisChoices(arisOrbs, newOrb) { newOrb = it }
          Text("Images · Cloudflare Workers AI", style = MaterialTheme.typography.titleMedium)
          Text("FLUX.2 Klein sends your image prompt and, for selfies only, your saved fictional face to Cloudflare. Usage counts toward your plan. Save images before clearing chat.")
          OutlinedTextField(account, { account = it.trim().take(64) }, label = { Text("Cloudflare Account ID") }, singleLine = true, isError = account.isNotEmpty() && !ArisImages.validAccount(account))
          OutlinedTextField(imageToken, { imageToken = it.trim().take(512) }, label = { Text("Workers AI API token") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          if (hasFace) {
            Text("Saved face is active. Remove it to change the description.")
            TextButton(onClick = { hasFace = !ArisImages.reference(context).delete() }) { Text("Remove saved face now") }
          } else OutlinedTextField(appearance, { appearance = it.take(400) }, label = { Text("ARIS · adult fictional appearance") }, maxLines = 4)
          Text("Voice", style = MaterialTheme.typography.titleMedium)
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(cloudVoice, { cloudVoice = it })
            Text("Use ElevenLabs for spoken replies")
          }
          Text("When enabled, spoken text goes to ElevenLabs and uses your credits. Android voice handles errors and replies over 3,500 characters.")
          OutlinedTextField(eleven, { eleven = it.take(512) }, label = { Text("ElevenLabs API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          OutlinedTextField(voiceId, { voiceId = it.take(128) }, label = { Text("ElevenLabs Voice ID") }, singleLine = true)
          Text("AI provider", style = MaterialTheme.typography.titleMedium)
          ArisChoices(listOf("Gemini", "Groq", "OpenRouter"), newProvider) { newProvider = it }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(auto, { auto = it })
            Text("Automatic fallback")
          }
          Text("Keys are stored in encrypted preferences. On quota, timeout or temporary outage, fallback sends chat and relevant memory to the next configured provider, starting at your selection: Gemini → Groq → OpenRouter Free. OpenRouter may use different models. Web research and code testing skip OpenRouter.")
          OutlinedTextField(newRouter, { newRouter = it.take(512) }, label = { Text("OpenRouter API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          OutlinedTextField(newGroq, { newGroq = it.take(512) }, label = { Text("Groq API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          Text("Groq GPT-OSS 20B: create a key at console.groq.com/keys. Free-plan quotas and research tool availability vary. No automatic paid fallback.")
          OutlinedTextField(newKey, { newKey = it.take(512) }, label = { Text("Gemini API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          OutlinedTextField(newToken, { newToken = it.take(512) }, label = { Text("Fine-grained GitHub token (optional)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
          Text("GitHub token is sent only to GitHub. Approved file/issue results are stored locally and included in subsequent messages to the selected AI provider. Grant access only to chosen repositories.")
          OutlinedTextField(newModel, { newModel = it.take(108) }, label = { Text("Gemini model") }, singleLine = true, isError = !ArisDirectChat.validModel(newModel.trim()))
          OutlinedTextField(newMemory, { newMemory = it.take(ArisDirectChat.maxMemory) }, label = { Text("Memory and preferences") }, minLines = 3, maxLines = 8)
          Text("Edit or delete memory here. Nothing is learned silently.")
          OutlinedTextField(newSkill, { newSkill = it.take(3000) }, label = { Text("Reusable skill instructions") }, minLines = 2, maxLines = 4)
          Text("Agent plan adds one planner request and up to three follow-up requests after approved GitHub actions. Skills are instructions, not executable code. Review makes a second AI request. Research and code testing use provider-hosted tools; account access and quota may vary. Code runs in the provider sandbox, not your phone.")
        }
      },
      confirmButton = {
        TextButton(enabled = ArisDirectChat.validModel(newModel.trim()) && (!cloudVoice || (eleven.isNotBlank() && voiceId.trim().matches(Regex("[A-Za-z0-9_-]{1,128}")))), onClick = {
          val saved = prefs.commitSecureStrings(mapOf(
            ArisImages.accountKey to account.trim().ifBlank { null }, ArisImages.tokenKey to imageToken.trim().ifBlank { null },
            ArisImages.lookKey to appearance.trim(),
            "aris.router" to newRouter.trim().ifBlank { null }, "aris.fallback" to auto.toString(),
            "aris.theme" to newTheme, "aris.orb" to newOrb, elevenKeyName to eleven.trim().ifBlank { null },
            elevenVoiceName to voiceId.trim().ifBlank { null }, elevenEnabled to cloudVoice.toString(),
            keyName to newKey.trim().ifBlank { null }, groqKeyName to newGroq.trim().ifBlank { null }, providerName to newProvider, tokenName to newToken.trim().ifBlank { null }, modelName to newModel.trim(), memoryName to newMemory, skillName to newSkill))
          if (saved) {
            routerKey = newRouter.trim()
            fallback = auto
            theme = newTheme
            orb = newOrb
            switched = ""
            key = newKey.trim()
            groqKey = newGroq.trim()
            provider = newProvider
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
    text = { Text("Unsaved chat images will be deleted. Saved face, memory and gateway conversations stay.") },
    confirmButton = { TextButton(onClick = { prefs.remove(historyName); history.mapNotNull { it.imageId }.forEach { ArisImages.file(context, it).delete() }; history = emptyList(); confirmClear = false }) { Text("Clear") } },
    dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
  )
  if (tools) AlertDialog(
    onDismissRequest = { tools = false },
    title = { Text("Phone tools") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { tools = false; draft = "/image " + draft.removePrefix("/image ").removePrefix("/selfie ") }) { Text("Create image") }
        TextButton(onClick = { tools = false; draft = "/selfie " + draft.removePrefix("/selfie ").removePrefix("/image ") }) { Text("ARIS selfie") }
        TextButton(onClick = { tools = false; settings = true }) { Text("Image settings") }
        ArisBriefingButton()
        TextButton(onClick = { tools = false; if (!arisOpenWhatsApp(context)) error = "WhatsApp could not be opened." }) { Text("Open WhatsApp") }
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
          if (action.github) Text("This request goes to GitHub. The result will be visible in chat and included in later AI requests.")
          else if (action.name == "remember_fact") Text("Saved on this device. Relevant memory may be sent to the selected AI provider in future conversations.")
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
                      val next = request(
                        history,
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
            action.name == "open_app" -> saveTurns(ArisTurn("model", if (arisOpenWhatsApp(context)) "WhatsApp opened." else "WhatsApp could not be opened."))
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
  contactRequest?.let { action ->
    ArisNamedContactDialog(action, onClose = { contactRequest = null }, onResult = { result ->
      contactRequest = null
      saveTurns(ArisTurn("model", result))
    })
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
}

@Composable
private fun ArisChoices(items: List<String>, selected: String, choose: (String) -> Unit) {
  Row(Modifier.horizontalScroll(rememberScrollState())) {
    items.forEach { name ->
      TextButton(onClick = { choose(name) }) { Text(if (name == selected) "✓ $name" else name) }
    }
  }
}
