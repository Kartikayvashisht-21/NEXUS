package ai.openclaw.app.ui

import ai.openclaw.app.standalone.ArisImages
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ArisImageCard(id: String, selfie: Boolean) {
  val context = LocalContext.current
  val source = ArisImages.file(context, id)
  val scope = rememberCoroutineScope()
  val preview by produceState<Bitmap?>(null, id) {
    value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(source.path) }
  }
  fun notice(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
  val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
    if (uri != null) scope.launch {
      val success = withContext(Dispatchers.IO) {
        runCatching {
          checkNotNull(context.contentResolver.openOutputStream(uri)).use { out -> source.inputStream().use { it.copyTo(out) } }
        }.isSuccess
      }
      notice(if (success) "Saved" else "Could not save image")
    }
  }
  val bitmap = preview
  if (bitmap != null) {
    Image(bitmap.asImageBitmap(), "AI-generated image", Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)))
    Row(Modifier.horizontalScroll(rememberScrollState())) {
      TextButton(onClick = { save.launch("ARIS-$id.jpg") }) { Text("Save") }
      TextButton(onClick = {
        scope.launch {
          try {
            val copy = withContext(Dispatchers.IO) {
              val folder = File(context.cacheDir, "exports").apply { mkdirs() }
              source.copyTo(File(folder, "ARIS-$id.jpg"), overwrite = true)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copy)
            val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
              .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, "Share image"))
          } catch (_: Exception) { notice("Could not share image") }
        }
      }) { Text("Share") }
      if (selfie) TextButton(onClick = {
        scope.launch {
          val success = withContext(Dispatchers.IO) {
            runCatching {
              val small = Bitmap.createScaledBitmap(bitmap, 480, 480, true)
              val target = ArisImages.reference(context)
              val temp = File(target.parentFile, "portrait.tmp")
              temp.outputStream().use { check(small.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
              check(temp.renameTo(target))
            }.isSuccess
          }
          notice(if (success) "Face saved for future ARIS selfies" else "Could not save reference")
        }
      }) { Text("Use this face") }
    }
  } else Text(if (source.exists()) "Loading preview…" else "Image unavailable")
}
