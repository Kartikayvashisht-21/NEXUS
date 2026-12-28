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
            if (!number.startsWith("+")) {
              warn("Save this contact with the country code, for example +91.")
            } else {
              val link = Uri.parse("https://wa.me").buildUpon().appendPath(number.drop(1)).appendQueryParameter("text", draft).build()
              launch(Intent(Intent.ACTION_VIEW, link).setPackage("com.whatsapp"))
            }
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
