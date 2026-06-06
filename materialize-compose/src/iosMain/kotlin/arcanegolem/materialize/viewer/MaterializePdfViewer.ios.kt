package arcanegolem.materialize.viewer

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
import androidx.compose.ui.viewinterop.UIKitView
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfCacheReadResult
import arcanegolem.materialize.core.PdfCacheWriteResult
import arcanegolem.materialize.core.PdfDocumentSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.statement.bodyAsBytes
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.PDFKit.PDFDocument
import platform.PDFKit.PDFView
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.remove

/**
 * iOS actual implementation of [MaterializePdfViewer].
 *
 * The common Compose entry point is backed by native PDFKit through Compose's UIKit interop. URL
 * sources are downloaded with Ktor/Darwin so shared headers are honored. Byte and URL sources are
 * written to temporary files because PDFKit's URL initializer handles larger documents more
 * predictably than keeping all bytes bridged as `NSData`.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun MaterializePdfViewer(
  source: PdfDocumentSource,
  modifier: Modifier,
  lazyConfig: PdfLazyViewerConfig,
  cacheOptions: PdfCacheOptions?,
  errorContent: @Composable (error: MaterializeError, retry: () -> Unit) -> Unit,
) {
  var retryNonce by remember(source, cacheOptions) { mutableIntStateOf(0) }
  val loadResult by produceState<IosPdfLoadResult>(
    initialValue = IosPdfLoadResult.Loading,
    key1 = source,
    key2 = retryNonce,
    key3 = cacheOptions,
  ) {
    value = source.loadPdfDocument(cacheOptions)
  }

  DisposableEffect(loadResult) {
    onDispose {
      (loadResult as? IosPdfLoadResult.Success)?.temporaryPath?.let(::removeTemporaryFile)
    }
  }

  when (val result = loadResult) {
    IosPdfLoadResult.Loading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    is IosPdfLoadResult.Failure -> errorContent(result.error) {
      retryNonce += 1
    }
    is IosPdfLoadResult.Success -> {
      UIKitView(
        modifier = modifier,
        factory = {
          PDFView().apply {
            autoScales = true
            document = result.document
          }
        },
        update = { pdfView ->
          if (pdfView.document != result.document) {
            pdfView.document = result.document
            pdfView.autoScales = true
          }
        },
      )
    }
  }
}

private sealed interface IosPdfLoadResult {
  data object Loading : IosPdfLoadResult
  data class Success(
    val document: PDFDocument,
    val temporaryPath: String? = null,
  ) : IosPdfLoadResult
  data class Failure(val error: MaterializeError) : IosPdfLoadResult
}

@OptIn(ExperimentalForeignApi::class)
private suspend fun PdfDocumentSource.loadPdfDocument(cacheOptions: PdfCacheOptions?): IosPdfLoadResult {
  return runCatching {
    readCachedPdfDocument(cacheOptions)?.let { return@runCatching it }

    when (this) {
      is PdfDocumentSource.Bytes -> {
        if (bytes.isEmpty()) {
          return@runCatching IosPdfLoadResult.Failure(
            MaterializeError.SourceUnavailable(
              message = "PDF data is empty",
            )
          )
        }
        bytes.toPdfDocumentLoadResult(identifier, cacheOptions)
      }
      is PdfDocumentSource.FilePath -> {
        PDFDocument(uRL = NSURL.fileURLWithPath(path)).toLoadResult()
      }
      is PdfDocumentSource.Url -> {
        val sourceHeaders = headers
        val bytes = iosPdfHttpClient.get(url) {
          headers {
            sourceHeaders.forEach { (name, value) ->
              append(name, value)
            }
          }
        }.bodyAsBytes()
        if (bytes.isEmpty()) {
          return@runCatching IosPdfLoadResult.Failure(
            MaterializeError.SourceUnavailable(
              message = "Downloaded PDF data is empty",
            )
          )
        }
        bytes.toPdfDocumentLoadResult(identifier, cacheOptions)
      }
      else -> IosPdfLoadResult.Failure(
        MaterializeError.UnsupportedDocument(
          message = "Unsupported shared PDF source: ${this::class.simpleName}",
        )
      )
    }
  }.getOrElse { throwable ->
    throwable.toLoadFailure()
  }
}

private suspend fun PdfDocumentSource.readCachedPdfDocument(
  cacheOptions: PdfCacheOptions?,
): IosPdfLoadResult? {
  val options = cacheOptions ?: return null
  val store = options.store ?: return null
  if (!options.readEnabled) return null

  return when (val read = store.read(identifier)) {
    is PdfCacheReadResult.Bytes -> read.bytes.toTemporaryPdfDocument(read.identifier)
    is PdfCacheReadResult.CachedPath -> PDFDocument(
      uRL = NSURL.fileURLWithPath(read.path)
    ).toLoadResult()
    is PdfCacheReadResult.Failure -> {
      if (options.failOnReadError) IosPdfLoadResult.Failure(read.error) else null
    }
    PdfCacheReadResult.Miss -> {
      val path = store.cachedPathFor(identifier) ?: return null
      PDFDocument(uRL = NSURL.fileURLWithPath(path)).toLoadResult()
    }
  }
}

private suspend fun ByteArray.toPdfDocumentLoadResult(
  identifier: String,
  cacheOptions: PdfCacheOptions?,
): IosPdfLoadResult {
  val options = cacheOptions
  val store = options?.store

  if (store != null && options.writeEnabled) {
    when (val write = store.write(identifier, this)) {
      is PdfCacheWriteResult.Success -> {
        val path = write.path
        if (path != null) {
          return PDFDocument(uRL = NSURL.fileURLWithPath(path)).toLoadResult()
        }
      }
      is PdfCacheWriteResult.Failure -> {
        if (options.failOnWriteError) {
          return IosPdfLoadResult.Failure(write.error)
        }
      }
    }
  }

  return toTemporaryPdfDocument(identifier)
}

private fun ByteArray.toTemporaryPdfDocument(identifier: String): IosPdfLoadResult {
  val temporaryFile = writeToTemporaryPdfFile(this, identifier) ?: return IosPdfLoadResult.Failure(
    MaterializeError.CacheWriteFailed(
      message = "Unable to write temporary PDF document on iOS",
    )
  )
  return PDFDocument(uRL = temporaryFile.url).toLoadResult(temporaryPath = temporaryFile.path)
}

private val iosPdfHttpClient: HttpClient by lazy {
  HttpClient(Darwin) {
    expectSuccess = true
  }
}

private fun PDFDocument?.toLoadResult(
  temporaryPath: String? = null,
): IosPdfLoadResult {
  return if (this == null) {
    temporaryPath?.let(::removeTemporaryFile)
    IosPdfLoadResult.Failure(
      MaterializeError.UnsupportedDocument(
        message = "Unable to open PDF document on iOS",
      )
    )
  } else {
    IosPdfLoadResult.Success(document = this, temporaryPath = temporaryPath)
  }
}

private fun Throwable.toLoadFailure(): IosPdfLoadResult.Failure {
  val error = when (this) {
    is ResponseException -> MaterializeError.HttpStatus(
      statusCode = response.status.value,
      message = "HTTP ${response.status.value} while loading PDF",
      cause = this,
    )
    else -> MaterializeError.Network(
      message = message ?: "Unable to load PDF over network",
      cause = this,
    )
  }
  return IosPdfLoadResult.Failure(error)
}

private data class TemporaryPdfFile(
  val path: String,
  val url: NSURL,
)

@OptIn(ExperimentalForeignApi::class)
private fun writeToTemporaryPdfFile(
  bytes: ByteArray,
  identifier: String,
): TemporaryPdfFile? {
  val fileName = identifier
    .map { character -> if (character.isLetterOrDigit()) character else '_' }
    .joinToString(separator = "")
    .ifBlank { "document" }
  val path = NSTemporaryDirectory().trimEnd('/') + "/materialize_$fileName.pdf"
  val file = fopen(path, "wb") ?: return null

  try {
    if (bytes.isNotEmpty()) {
      bytes.usePinned { pinned ->
        fwrite(
          pinned.addressOf(0),
          1.convert(),
          bytes.size.convert(),
          file,
        )
      }
    }
  } finally {
    fclose(file)
  }

  return TemporaryPdfFile(
    path = path,
    url = NSURL.fileURLWithPath(path),
  )
}

private fun removeTemporaryFile(path: String) {
  remove(path)
}
