package arcanegolem.materialize.providers

import android.content.Context
import android.os.ParcelFileDescriptor
import arcanegolem.materialize.core.KtorPdfDocumentLoader
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfCacheKey
import arcanegolem.materialize.core.PdfCacheReadResult
import arcanegolem.materialize.core.PdfCacheWriteResult
import arcanegolem.materialize.core.PdfDocumentSource
import arcanegolem.materialize.core.PdfLoadResult
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

sealed interface PdfProviderOpenResult {
  data class Success(
    val parcelFileDescriptor: ParcelFileDescriptor,
    val cleanup: () -> Unit = {},
  ) : PdfProviderOpenResult

  data class Failure(val error: MaterializeError) : PdfProviderOpenResult
}

class PdfProviderResolver(
  private val context: Context,
  private val cacheOptions: PdfCacheOptions = PdfCacheOptions(
    store = AndroidPdfCacheStore(context.applicationContext),
  ),
) {
  suspend fun open(provider: PdfProvider): PdfProviderOpenResult {
    return try {
      provider.openCached()?.let { return it }

      when (provider) {
        is PdfProvider.FilePathProvider -> {
          val file = File(provider.path)
          if (!file.isFile || !file.canRead()) {
            return PdfProviderOpenResult.Failure(
              MaterializeError.SourceUnavailable(
                message = "PDF file path is not readable",
              )
            )
          }

          if (!cacheOptions.writeEnabled || cacheOptions.store == null) {
            return file.openReadOnly()
          }

          file.readBytes().writeAndOpen(provider.identifier)
        }

        is PdfProvider.UnsupportedProvider -> PdfProviderOpenResult.Failure(
          MaterializeError.UnsupportedDocument(
            message = provider.reason,
          )
        )

        else -> provider.readBytes().let { bytesResult ->
          when (bytesResult) {
            is ProviderBytesResult.Success -> bytesResult.bytes.writeAndOpen(provider.identifier)
            is ProviderBytesResult.Failure -> PdfProviderOpenResult.Failure(bytesResult.error)
          }
        }
      }
    } catch (e: SecurityException) {
      PdfProviderOpenResult.Failure(
        MaterializeError.PermissionDenied(
          message = "Permission denied while opening PDF source",
          cause = e,
        )
      )
    } catch (e: FileNotFoundException) {
      PdfProviderOpenResult.Failure(
        MaterializeError.SourceUnavailable(
          message = "PDF source was not found",
          cause = e,
        )
      )
    } catch (e: IOException) {
      PdfProviderOpenResult.Failure(
        MaterializeError.CacheWriteFailed(
          message = "Unable to cache PDF source",
          cause = e,
        )
      )
    } catch (e: Throwable) {
      PdfProviderOpenResult.Failure(
        MaterializeError.Unknown(
          message = "Unable to open PDF source",
          cause = e,
        )
      )
    }
  }

  private suspend fun PdfProvider.openCached(): PdfProviderOpenResult? {
    val store = cacheOptions.store ?: return null
    if (!cacheOptions.readEnabled) return null

    return when (val read = store.read(identifier)) {
      is PdfCacheReadResult.CachedPath -> File(read.path).openReadOnlyOrCacheFailure()
      is PdfCacheReadResult.Bytes -> read.bytes.openTemporary(identifier)
      is PdfCacheReadResult.Failure -> {
        if (cacheOptions.failOnReadError) {
          PdfProviderOpenResult.Failure(read.error)
        } else {
          null
        }
      }
      PdfCacheReadResult.Miss -> {
        store.cachedPathFor(identifier)?.let { path ->
          File(path).openReadOnlyOrCacheFailure()
        }
      }
    }
  }

  private suspend fun PdfProvider.readBytes(): ProviderBytesResult {
    return when (this) {
      is PdfProvider.BytesProvider -> ProviderBytesResult.Success(bytes)
      is PdfProvider.UriProvider -> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
          input.readBytes()
        } ?: return ProviderBytesResult.Failure(
          MaterializeError.SourceUnavailable(
            message = "Unable to open PDF content URI",
          )
        )
        ProviderBytesResult.Success(bytes)
      }
      is PdfProvider.ResProvider -> ProviderBytesResult.Success(
        context.resources.openRawResource(resId).use { input -> input.readBytes() }
      )
      is PdfProvider.UrlProvider -> {
        when (
          val result = KtorPdfDocumentLoader().load(
            PdfDocumentSource.Url(
              url = url,
              identifier = identifier,
              headers = headers,
            )
          )
        ) {
          is PdfLoadResult.Bytes -> ProviderBytesResult.Success(result.bytes)
          is PdfLoadResult.CachedPath -> File(result.path).readBytesOrFailure()
          is PdfLoadResult.Failure -> ProviderBytesResult.Failure(result.error)
        }
      }
      is PdfProvider.FilePathProvider,
      is PdfProvider.UnsupportedProvider -> ProviderBytesResult.Failure(
        MaterializeError.UnsupportedDocument(
          message = "Unsupported byte source",
        )
      )
    }
  }

  private suspend fun ByteArray.writeAndOpen(identifier: String): PdfProviderOpenResult {
    val store = cacheOptions.store
    if (store == null || !cacheOptions.writeEnabled) {
      return openTemporary(identifier)
    }

    return when (val write = store.write(identifier, this)) {
      is PdfCacheWriteResult.Success -> {
        val path = write.path
        if (path == null) {
          openTemporary(identifier)
        } else {
          File(path).openReadOnlyOrCacheFailure()
        }
      }
      is PdfCacheWriteResult.Failure -> {
        if (cacheOptions.failOnWriteError) {
          PdfProviderOpenResult.Failure(write.error)
        } else {
          openTemporary(identifier)
        }
      }
    }
  }

  private fun File.openReadOnlyOrCacheFailure(): PdfProviderOpenResult {
    return if (isFile && canRead()) {
      openReadOnly()
    } else {
      PdfProviderOpenResult.Failure(
        MaterializeError.CacheReadFailed(
          message = "Cached PDF path is not readable",
        )
      )
    }
  }

  private fun File.openReadOnly(): PdfProviderOpenResult.Success {
    return PdfProviderOpenResult.Success(
      parcelFileDescriptor = ParcelFileDescriptor.open(this, ParcelFileDescriptor.MODE_READ_ONLY),
    )
  }

  private fun ByteArray.openTemporary(identifier: String): PdfProviderOpenResult {
    val directory = File(context.cacheDir, "materialize_pdf_temp").apply { mkdirs() }
    val temp = File.createTempFile(PdfCacheKey.document(identifier), ".pdf", directory)
    temp.outputStream().use { output -> output.write(this) }
    return PdfProviderOpenResult.Success(
      parcelFileDescriptor = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY),
      cleanup = { temp.delete() },
    )
  }

  private fun File.readBytesOrFailure(): ProviderBytesResult {
    return try {
      if (!isFile || !canRead()) {
        ProviderBytesResult.Failure(
          MaterializeError.CacheReadFailed(
            message = "Cached PDF path is not readable",
          )
        )
      } else {
        ProviderBytesResult.Success(readBytes())
      }
    } catch (e: IOException) {
      ProviderBytesResult.Failure(
        MaterializeError.CacheReadFailed(
          message = "Unable to read cached PDF",
          cause = e,
        )
      )
    }
  }
}

private sealed interface ProviderBytesResult {
  data class Success(val bytes: ByteArray) : ProviderBytesResult
  data class Failure(val error: MaterializeError) : ProviderBytesResult
}
