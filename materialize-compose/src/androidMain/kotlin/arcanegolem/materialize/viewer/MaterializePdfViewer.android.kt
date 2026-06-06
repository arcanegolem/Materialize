package arcanegolem.materialize.viewer

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import arcanegolem.materialize.android.AndroidPdfDocumentInteractor
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfDocumentSource
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.providers.PdfProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android actual implementation of [MaterializePdfViewer].
 *
 * Android supports [PdfDocumentSource.Bytes], [PdfDocumentSource.Url], and
 * [PdfDocumentSource.FilePath]. File paths are converted to file `Uri`s. Prefer content `Uri`s from
 * your app layer when working with Android storage access framework permissions.
 */
@Composable
actual fun MaterializePdfViewer(
  source: PdfDocumentSource,
  modifier: Modifier,
  lazyConfig: PdfLazyViewerConfig,
  cacheOptions: PdfCacheOptions?,
  errorContent: @Composable (error: MaterializeError, retry: () -> Unit) -> Unit,
) {
  val context = LocalContext.current.applicationContext
  val interactor = remember(context, cacheOptions) { AndroidPdfDocumentInteractor(context, cacheOptions) }
  var retryKey by remember(source, cacheOptions) { mutableIntStateOf(0) }

  val openState by produceState<MaterializeAndroidOpenState>(
    initialValue = MaterializeAndroidOpenState.Loading,
    key1 = source,
    key2 = retryKey,
    key3 = cacheOptions,
  ) {
    value = MaterializeAndroidOpenState.Loading
    val result = withContext(Dispatchers.IO) {
      interactor.open(source.toPdfProvider())
    }
    value = when (result) {
      is PdfOpenResult.Failure -> MaterializeAndroidOpenState.Failure(result.error)
      is PdfOpenResult.Success -> MaterializeAndroidOpenState.Success(result.document)
    }
  }

  DisposableEffect(openState) {
    val document = (openState as? MaterializeAndroidOpenState.Success)?.document
    onDispose {
      document?.close()
    }
  }

  when (val state = openState) {
    MaterializeAndroidOpenState.Loading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is MaterializeAndroidOpenState.Failure -> errorContent(state.error) {
      retryKey += 1
    }
    is MaterializeAndroidOpenState.Success -> {
      PdfLazyColumnViewer(
        document = state.document,
        modifier = modifier,
        config = lazyConfig,
      )
    }
  }
}

private sealed interface MaterializeAndroidOpenState {
  data object Loading : MaterializeAndroidOpenState
  data class Success(val document: PdfDocumentSession<Bitmap>) : MaterializeAndroidOpenState
  data class Failure(val error: MaterializeError) : MaterializeAndroidOpenState
}

private fun PdfDocumentSource.toPdfProvider(): PdfProvider {
  return when (this) {
    is PdfDocumentSource.Bytes -> PdfProvider.BytesProvider(
      bytes = bytes,
      bitmapScale = 1,
      identifier = identifier,
    )
    is PdfDocumentSource.Url -> PdfProvider.UrlProvider(
      url = url,
      bitmapScale = 1,
      identifier = identifier,
      headers = headers,
    )
    is PdfDocumentSource.FilePath -> PdfProvider.FilePathProvider(
      path = path,
      bitmapScale = 1,
      identifier = identifier,
    )
    else -> PdfProvider.UnsupportedProvider(
      reason = "Unsupported shared PDF source: ${this::class.simpleName}",
      bitmapScale = 1,
      identifier = identifier,
    )
  }
}
