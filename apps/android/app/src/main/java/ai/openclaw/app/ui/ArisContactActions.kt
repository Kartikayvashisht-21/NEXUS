package ai.openclaw.app.ui

import ai.openclaw.app.ui.design.ClawSecondaryButton
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

// Only the selected phone row is granted by Android. Never include it in an agent prompt.
@Composable
internal fun ArisContactActions(initialDraft: String = "") {
  val context = LocalContext.current
  var recipient by remember { mutableStateOf<Pair<String, String>?>(null) }
  var draft by remember(initialDraft) { mutableStateOf(initialDraft) }
  fun warn(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
  fun close() {
    recipient = null
    draft = initialDraft
  }
  fun launch(intent: Intent) {
    runCatching { context.startActivity(intent) }
      .onSuccess { close() }
      .onFailure { warn("No compatible app found. Check your phone settings.") }
  }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val uri = result.data?.data
      recipient = runCatching {
        require(uri != null && uri.scheme == "content" && uri.authority == "com.android.contacts")
        context.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use { cursor ->
          if (!cursor.moveToFirst()) return@use null
          val number = arisDialNumber(cursor.getString(1).orEmpty()) ?: return@use null
          cursor.getString(0).orEmpty() to number
        }
      }.getOrNull()
      if (recipient == null) warn("Choose a contact with a valid phone number.")
    }
  }
  ClawSecondaryButton(
    text = "Call or message a contact",
    modifier = Modifier.fillMaxWidth(),
    onClick = {
      runCatching { picker.launch(Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE)) }
        .onFailure { warn("Install or enable the Android Contacts app.") }
    },
  )
  recipient?.let { (name, number) ->
    AlertDialog(
      onDismissRequest = { close() },
      title = { Text(name.ifBlank { "Selected contact" }, maxLines = 2) },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
          Text(number)
          OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("Message") }, maxLines = 4)
          TextButton(onClick = { launch(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }) {
            Text("Open dialler")
          }
          TextButton(onClick = {
            launch(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)).putExtra("sms_body", draft))
          }) { Text("Draft SMS") }
          TextButton(onClick = {
            if (arisLaunchRecipient(context, number, "whatsapp", draft)) close()
            else warn("Check WhatsApp installation and the contact's international phone number.")
          }) { Text("Draft in WhatsApp") }
          Text("Review and confirm in the other app. No contact or draft goes to the AI.")
        }
      },
      confirmButton = { TextButton(onClick = { close() }) { Text("Cancel") } },
    )
  }
}

internal fun arisDialNumber(raw: String): String? {
  val number = raw.filterNot { it.isWhitespace() || it in "().-" }
  return number.takeIf { it.matches(Regex("[+]?[0-9]{3,15}")) }
}

internal fun arisRequestedWhatsApp(message: String): Boolean =
  message.trim().lowercase().trimEnd('.', '!', '?').replace(Regex("\\s+"), " ") in setOf(
    "open whatsapp", "open whatsapp please", "whatsapp kholo", "whatsapp khol do", "whatsapp open karo", "whatsapp open kro", "व्हाट्सएप खोलो", "व्हाट्सऐप खोलो",
  )

internal fun arisLocalActionPrompt(message: String): Boolean =
  Regex("(?i)\\b(github|whatsapp|sms|call|dial|contact|calendar|remind|remember|repository|commit|pull request)\\b|याद|कॉल|व्हाट्स").containsMatchIn(message)

internal fun arisOpenWhatsApp(context: android.content.Context): Boolean =
  listOf("com.whatsapp", "com.whatsapp.w4b").any { pkg ->
    runCatching {
      val intent = context.packageManager.getLaunchIntentForPackage(pkg)
        ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
      context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
  }

private fun arisWhatsAppNumber(raw: String): String? {
  val number = arisDialNumber(raw) ?: return null
  if (number.startsWith("+")) return number.drop(1).takeIf { it.length in 7..15 }
  val region = java.util.Locale.getDefault().country.ifBlank { "IN" }
  return android.telephony.PhoneNumberUtils.formatNumberToE164(number, region)?.removePrefix("+")
}

private fun arisLaunchRecipient(context: android.content.Context, number: String, channel: String, body: String): Boolean {
  if (channel == "whatsapp") {
    val international = arisWhatsAppNumber(number) ?: return false
    val uri = Uri.parse("https://wa.me").buildUpon().appendPath(international).appendQueryParameter("text", body).build()
    return listOf("com.whatsapp", "com.whatsapp.w4b").any { pkg ->
      runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg)) }.isSuccess
    }
  }
  val intent = if (channel == "call") Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
  else Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)).putExtra("sms_body", body)
  return runCatching { context.startActivity(intent) }.isSuccess
}

@Composable
internal fun ArisNamedContactDialog(action: ai.openclaw.app.standalone.ArisAction, onClose: () -> Unit, onResult: (String) -> Unit) {
  val context = LocalContext.current
  var granted by remember { mutableStateOf(androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED) }
  var matches by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
  var failure by remember { mutableStateOf(false) }
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
  val name = action.field("contact")
  val channel = action.field("channel")
  fun open(number: String) {
    if (arisLaunchRecipient(context, number, channel, action.field("body"))) onResult("Opened ${if (channel == "call") "dialler" else "$channel draft"}. Confirm the call or send in the phone app.")
    else failure = true
  }
  androidx.compose.runtime.LaunchedEffect(granted, name) {
    if (granted) {
      matches = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
          val found = mutableListOf<Pair<String, String>>()
          context.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), "${Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$name%"), null)?.use { c ->
            while (c.moveToNext() && found.size < 50) {
              val number = arisDialNumber(c.getString(1).orEmpty()) ?: continue
              found += c.getString(0).orEmpty() to number
            }
          }
          found.distinct()
        }.getOrDefault(emptyList())
      }
      val exact = matches.orEmpty().filter { it.first.equals(name, ignoreCase = true) }
      if (exact.size == 1) open(exact.single().second)
    }
  }
  AlertDialog(onDismissRequest = onClose, title = { Text("Find $name") }, text = {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      if (!granted) {
        Text("Allow contacts access to find the requested name locally. No phone numbers are shared with AI.")
        TextButton(onClick = { permission.launch(android.Manifest.permission.READ_CONTACTS) }) { Text("Allow contacts") }
      } else if (matches == null) Text("Looking up contacts…")
      else if (matches.orEmpty().isEmpty()) Text("No match found. Choose a contact manually.")
      else matches.orEmpty().forEach { (display, number) ->
        TextButton(onClick = { open(number) }) { Text("$display · $number") }
      }
      if (failure) Text("Could not open the app. Check the number, country code and installed apps.")
      ArisContactActions(initialDraft = action.field("body"))
    }
  }, confirmButton = { TextButton(onClick = onClose) { Text("Close") } })
}
