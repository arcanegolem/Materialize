package arcanegolem.materialize.core

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.statement.bodyAsBytes
import kotlin.coroutines.cancellation.CancellationException

/**
 * Loads portable PDF sources into bytes.
 *
 * This loader layer is useful before a platform renderer is available, for example when shared code
 * needs to download a remote PDF and hand bytes to Android, iOS, or a cache implementation.
 */
interface PdfDocumentLoader {
  /**
   * Loads [source] into a byte payload or a typed [MaterializeError].
   */
  suspend fun load(source: PdfDocumentSource): PdfLoadResult
}

/**
 * Result of loading a portable PDF source.
 */
sealed interface PdfLoadResult {
  /**
   * Loaded PDF bytes.
   *
   * @param bytes Complete PDF file contents.
   * @param identifier Stable document identity copied from the source.
   * @param cachePath Optional platform-readable path where these bytes were cached.
   */
  data class Bytes(
    val bytes: ByteArray,
    val identifier: String,
    val cachePath: String? = null,
  ) : PdfLoadResult

  /**
   * Loaded PDF is available at a platform-readable cached path.
   *
   * Common code should treat this as a handoff to a platform backend. Use [Bytes] when a portable
   * byte payload is required.
   */
  data class CachedPath(
    val path: String,
    val identifier: String,
  ) : PdfLoadResult

  /**
   * Failed load with a typed Materialize error.
   */
  data class Failure(
    val error: MaterializeError,
  ) : PdfLoadResult
}

/**
 * Ktor-backed portable loader for byte and URL sources.
 *
 * File paths are platform-specific and intentionally return [MaterializeError.UnsupportedDocument]
 * from this common loader.
 */
class KtorPdfDocumentLoader(
  private val client: HttpClient = HttpClient(),
  private val cacheOptions: PdfCacheOptions = PdfCacheOptions.Disabled,
) : PdfDocumentLoader {
  override suspend fun load(source: PdfDocumentSource): PdfLoadResult {
    val cached = source.readCachedBytes()
    if (cached != null) return cached

    return when (source) {
      is PdfDocumentSource.Bytes -> source.bytes.toLoadResult(source.identifier)
      is PdfDocumentSource.Url -> loadUrl(source)
      is PdfDocumentSource.FilePath -> PdfLoadResult.Failure(
        MaterializeError.UnsupportedDocument(
          message = "File path loading is platform-specific and must be handled by an actual loader",
        )
      )
      else -> PdfLoadResult.Failure(
        MaterializeError.UnsupportedDocument(
          message = "This PDF source requires a platform-specific loader",
        )
      )
    }
  }

  private suspend fun loadUrl(source: PdfDocumentSource.Url): PdfLoadResult {
    return try {
      val response = client.get(source.url) {
        headers {
          source.headers.forEach { (name, value) -> append(name, value) }
        }
      }

      if (response.status.value !in 200..299) {
        PdfLoadResult.Failure(
          MaterializeError.HttpStatus(
            statusCode = response.status.value,
            message = "PDF request failed with HTTP ${response.status.value}",
          )
        )
      } else {
        response.bodyAsBytes().toLoadResult(source.identifier)
      }
    } catch (e: CancellationException) {
      PdfLoadResult.Failure(MaterializeError.Cancelled(cause = e))
    } catch (e: Throwable) {
      PdfLoadResult.Failure(
        MaterializeError.Network(
          message = "Unable to download PDF",
          cause = e,
        )
      )
    }
  }

  private suspend fun PdfDocumentSource.readCachedBytes(): PdfLoadResult? {
    val store = cacheOptions.store ?: return null
    if (!cacheOptions.readEnabled) return null

    return when (val result = store.read(identifier)) {
      is PdfCacheReadResult.Bytes -> PdfLoadResult.Bytes(
        bytes = result.bytes,
        identifier = result.identifier,
        cachePath = null,
      )
      is PdfCacheReadResult.CachedPath -> PdfLoadResult.CachedPath(
        path = result.path,
        identifier = result.identifier,
      )
      is PdfCacheReadResult.Failure -> {
        if (cacheOptions.failOnReadError) {
          PdfLoadResult.Failure(result.error)
        } else {
          null
        }
      }
      PdfCacheReadResult.Miss -> {
        val path = store.cachedPathFor(identifier)
        if (path == null) {
          null
        } else {
          PdfLoadResult.CachedPath(path = path, identifier = identifier)
        }
      }
    }
  }

  private suspend fun ByteArray.toLoadResult(identifier: String): PdfLoadResult {
    val store = cacheOptions.store
    if (store == null || !cacheOptions.writeEnabled) {
      return PdfLoadResult.Bytes(bytes = this, identifier = identifier)
    }

    return when (val write = store.write(identifier, this)) {
      is PdfCacheWriteResult.Success -> PdfLoadResult.Bytes(
        bytes = this,
        identifier = identifier,
        cachePath = write.path,
      )
      is PdfCacheWriteResult.Failure -> {
        if (cacheOptions.failOnWriteError) {
          PdfLoadResult.Failure(write.error)
        } else {
          PdfLoadResult.Bytes(bytes = this, identifier = identifier)
        }
      }
    }
  }
}
