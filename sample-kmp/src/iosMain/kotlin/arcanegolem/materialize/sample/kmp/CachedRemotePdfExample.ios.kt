package arcanegolem.materialize.sample.kmp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import arcanegolem.materialize.core.MemoryPdfCacheStore
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfDocumentSource
import arcanegolem.materialize.viewer.MaterializePdfViewer

@Composable
actual fun PlatformCachedRemotePdfExample(modifier: Modifier) {
  val cache = remember { MemoryPdfCacheStore() }

  Column(modifier = modifier.fillMaxSize()) {
    Text(
      text = "iOS KMP sample uses the common PDFKit-backed viewer with an in-memory cache. Use native MaterializeKit for persistent iOS cache experiments.",
      modifier = Modifier.padding(16.dp),
      style = MaterialTheme.typography.bodyLarge,
    )
    MaterializePdfViewer(
      source = PdfDocumentSource.Url(
        url = RemotePdfUrl,
        identifier = "cached-remote-ushakov-2025-ios-memory",
        headers = mapOf("User-Agent" to "MaterializeSample/1.0 iOS Cached PDF Viewer"),
      ),
      cacheOptions = PdfCacheOptions(store = cache),
      modifier = Modifier.weight(1f),
    )
  }
}
