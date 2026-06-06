package arcanegolem.materialize.sample.kmp

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import arcanegolem.materialize.android.AndroidPdfDocumentInteractor
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.providers.PdfProvider
import arcanegolem.materialize.viewer.PdfLazyColumnViewer
import arcanegolem.materialize.viewer.PdfLazyViewerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
actual fun PlatformPdfLazyColumnExample(modifier: Modifier) {
  val context = LocalContext.current.applicationContext
  val interactor = remember(context) { AndroidPdfDocumentInteractor(context) }
  var retryKey by remember { mutableStateOf(0) }

  val openState by produceState<LazyDocumentOpenState>(LazyDocumentOpenState.Loading, retryKey) {
    value = LazyDocumentOpenState.Loading
    val result = withContext(Dispatchers.IO) {
      interactor.open(
        PdfProvider.ResProvider(
          resId = context.samplePdfResourceId(),
          bitmapScale = 1,
          identifier = "sample_multipage_lazy",
        )
      )
    }

    value = when (result) {
      is PdfOpenResult.Failure -> LazyDocumentOpenState.Failure(result.error)
      is PdfOpenResult.Success -> LazyDocumentOpenState.Success(result.document)
    }
  }

  DisposableEffect(openState) {
    val stateToClose = openState
    onDispose {
      (stateToClose as? LazyDocumentOpenState.Success)?.document?.close()
    }
  }

  when (val state = openState) {
    LazyDocumentOpenState.Loading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is LazyDocumentOpenState.Failure -> {
      Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(state.error.message, style = MaterialTheme.typography.bodyLarge)
          Spacer(Modifier.height(12.dp))
          Button(onClick = { retryKey += 1 }) {
            Text("Retry")
          }
        }
      }
    }
    is LazyDocumentOpenState.Success -> {
      PdfLazyColumnViewer(
        document = state.document,
        modifier = modifier,
        config = PdfLazyViewerConfig(
          pageCacheMaxPixels = 16_000_000,
          tileCacheMaxPixels = 48_000_000,
          tileSizeSourcePx = 512,
          tilePrefetchViewportCount = 1,
        ),
      )
    }
  }
}

private sealed interface LazyDocumentOpenState {
  data object Loading : LazyDocumentOpenState
  data class Success(val document: PdfDocumentSession<Bitmap>) : LazyDocumentOpenState
  data class Failure(val error: MaterializeError) : LazyDocumentOpenState
}

private fun Context.samplePdfResourceId(): Int {
  val resId = resources.getIdentifier(
    "sample_multipage",
    "raw",
    "arcanegolem.materialize.sample.android",
  )
  if (resId == 0) {
    throw IllegalStateException("sample_multipage raw resource was not found in the Android sample app")
  }
  return resId
}
