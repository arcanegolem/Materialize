package arcanegolem.materialize.sample.kmp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import arcanegolem.materialize.core.PdfDocumentSource

@Composable
actual fun rememberPlatformSamplePdfSource(): PdfDocumentSource? {
  val context = LocalContext.current
  return remember(context) {
    val resourceId = context.resources.getIdentifier(
      "sample_multipage",
      "raw",
      "arcanegolem.materialize.sample.android",
    )
    if (resourceId == 0) {
      null
    } else {
      val bytes = context.resources.openRawResource(resourceId).use { input -> input.readBytes() }
      PdfDocumentSource.Bytes(
        bytes = bytes,
        identifier = "sample_multipage_common_entry",
      )
    }
  }
}
