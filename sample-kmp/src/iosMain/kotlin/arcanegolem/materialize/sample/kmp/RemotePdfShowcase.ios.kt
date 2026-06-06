package arcanegolem.materialize.sample.kmp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import arcanegolem.materialize.core.PdfDocumentSource
import arcanegolem.materialize.viewer.MaterializePdfViewer

@Composable
actual fun PlatformRemotePdfShowcase(modifier: Modifier) {
  Column(modifier = modifier.fillMaxSize()) {
    Text(
      text = "iOS uses the common Compose entry point backed by native PDFKit. Android-only lazy and pager primitives are shown in the Android sample.",
      modifier = Modifier.padding(16.dp),
      style = MaterialTheme.typography.bodyLarge,
    )
    MaterializePdfViewer(
      source = PdfDocumentSource.Url(
        url = "https://ndt-plus.ru/book_archive/010_Ushakov_2025.pdf",
        identifier = "remote-ushakov-2025-ios-common",
        headers = mapOf("User-Agent" to "MaterializeSample/1.0 iOS PDF Viewer"),
      ),
      modifier = Modifier.weight(1f),
    )
  }
}
