package arcanegolem.materialize.sample.kmp

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import arcanegolem.materialize.android.AndroidPdfDocumentInteractor
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.providers.AndroidPdfCacheStore
import arcanegolem.materialize.providers.PdfProvider
import arcanegolem.materialize.viewer.PdfLazyColumnViewer
import arcanegolem.materialize.viewer.PdfLazyViewerConfig
import arcanegolem.materialize.viewer.PdfPageColorMode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
actual fun PlatformCachedRemotePdfExample(modifier: Modifier) {
  val context = LocalContext.current.applicationContext
  val cacheDirectory = remember(context) {
    File(context.cacheDir, "materialize_sample_remote_pdf_cache")
  }
  val cacheFileName = "ushakov-2025.pdf"
  val cacheFile = remember(cacheDirectory) { File(cacheDirectory, cacheFileName) }
  val cacheStore = remember(context, cacheDirectory) {
    AndroidPdfCacheStore(
      context = context,
      directory = cacheDirectory,
      fileNameForIdentifier = { cacheFileName },
    )
  }
  val interactor = remember(context, cacheStore) {
    AndroidPdfDocumentInteractor(
      context = context,
      cacheOptions = PdfCacheOptions(store = cacheStore),
    )
  }

  var openState by remember { mutableStateOf<CachedRemoteOpenState>(CachedRemoteOpenState.Idle) }
  var status by remember { mutableStateOf("Tap Open. First run downloads and writes cache; later runs open the cached file before network.") }
  var openRequest by remember { mutableIntStateOf(0) }
  var cacheRefresh by remember { mutableIntStateOf(0) }

  val cacheExists = remember(cacheRefresh, openState) { cacheFile.isFile && cacheFile.canRead() }
  val cacheSize = remember(cacheRefresh, openState) { if (cacheExists) cacheFile.length() else 0L }

  LaunchedEffect(openRequest) {
    if (openRequest == 0) return@LaunchedEffect

    (openState as? CachedRemoteOpenState.Success)?.document?.close()
    openState = CachedRemoteOpenState.Loading
    val hadCacheBeforeOpen = cacheFile.isFile && cacheFile.canRead()
    status = if (hadCacheBeforeOpen) {
      "Opening cached document from ${cacheFile.name}."
    } else {
      "Downloading remote document and saving it to cache."
    }

    val result = withContext(Dispatchers.IO) {
      interactor.open(
        PdfProvider.UrlProvider(
          url = RemotePdfUrl,
          bitmapScale = 1,
          identifier = CachedRemoteIdentifier,
          headers = mapOf("User-Agent" to "MaterializeSample/1.0 Android Cached PDF Viewer"),
        )
      )
    }

    openState = when (result) {
      is PdfOpenResult.Failure -> {
        status = "Open failed. Cache exists: ${cacheFile.isFile}."
        CachedRemoteOpenState.Failure(result.error)
      }
      is PdfOpenResult.Success -> {
        cacheRefresh += 1
        status = if (hadCacheBeforeOpen) {
          "Opened from cache. Network was not needed by the resolver."
        } else {
          "Opened from URL and wrote cache for future launches."
        }
        CachedRemoteOpenState.Success(result.document)
      }
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      (openState as? CachedRemoteOpenState.Success)?.document?.close()
    }
  }

  Column(modifier = modifier.fillMaxSize().background(Color(0xFFF7F8FA))) {
    Surface(color = Color.White, tonalElevation = 2.dp) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("URL-backed cache demo", style = MaterialTheme.typography.titleMedium)
        Text(status, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF374151))
        Text(
          text = "Cache: ${if (cacheExists) "present" else "missing"} | ${cacheSize / 1024} KB | ${cacheFile.absolutePath}",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF4B5563),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { openRequest += 1 },
            enabled = openState !is CachedRemoteOpenState.Loading,
          ) {
            Text(if (cacheExists) "Open From Cache" else "Open URL")
          }
          OutlinedButton(
            onClick = {
              (openState as? CachedRemoteOpenState.Success)?.document?.close()
              openState = CachedRemoteOpenState.Idle
              status = "Closed document. Cache remains available for the next open."
              cacheRefresh += 1
            },
            enabled = openState is CachedRemoteOpenState.Success,
          ) {
            Text("Close")
          }
          OutlinedButton(
            onClick = {
              (openState as? CachedRemoteOpenState.Success)?.document?.close()
              openState = CachedRemoteOpenState.Idle
              cacheFile.delete()
              status = "Cache file cleared. Next open downloads again."
              cacheRefresh += 1
            },
            enabled = openState !is CachedRemoteOpenState.Loading,
          ) {
            Text("Clear Cache")
          }
        }
      }
    }

    when (val state = openState) {
      CachedRemoteOpenState.Idle -> CachedRemoteEmptyState(
        cacheExists = cacheExists,
        modifier = Modifier.weight(1f),
      )
      CachedRemoteOpenState.Loading -> Box(
        modifier = Modifier.weight(1f).fillMaxSize(),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator()
      }
      is CachedRemoteOpenState.Failure -> CachedRemoteError(
        error = state.error,
        modifier = Modifier.weight(1f),
      )
      is CachedRemoteOpenState.Success -> PdfLazyColumnViewer(
        document = state.document,
        modifier = Modifier.weight(1f).testTag("cached-remote-lazy-viewer"),
        config = PdfLazyViewerConfig(
          tileSizeSourcePx = 512,
          tilePrefetchViewportCount = 1,
          pageCacheMaxPixels = 24_000_000,
          tileCacheMaxPixels = 64_000_000,
          pageColorMode = PdfPageColorMode.Night,
        ),
      )
    }
  }
}

private sealed interface CachedRemoteOpenState {
  data object Idle : CachedRemoteOpenState
  data object Loading : CachedRemoteOpenState
  data class Success(val document: PdfDocumentSession<Bitmap>) : CachedRemoteOpenState
  data class Failure(val error: MaterializeError) : CachedRemoteOpenState
}

@Composable
private fun CachedRemoteEmptyState(
  cacheExists: Boolean,
  modifier: Modifier,
) {
  Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = if (cacheExists) "Cached PDF is ready." else "No cached PDF yet.",
        style = MaterialTheme.typography.titleMedium,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = if (cacheExists) {
          "Tap Open From Cache to render without downloading."
        } else {
          "Tap Open URL to download and persist the document."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFF4B5563),
      )
    }
  }
}

@Composable
private fun CachedRemoteError(
  error: MaterializeError,
  modifier: Modifier,
) {
  Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Text(error.message, style = MaterialTheme.typography.bodyLarge, color = Color(0xFF9F1239))
  }
}

private const val CachedRemoteIdentifier = "cached-remote-ushakov-2025"
