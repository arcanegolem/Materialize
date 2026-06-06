package arcanegolem.materialize.providers

import android.content.Context
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfCacheKey
import arcanegolem.materialize.core.PdfCacheReadResult
import arcanegolem.materialize.core.PdfCacheStore
import arcanegolem.materialize.core.PdfCacheWriteResult
import java.io.File
import java.io.IOException

/**
 * Android filesystem-backed PDF cache store.
 *
 * Consumers can pass a custom [directory] and [fileNameForIdentifier] to control where and how
 * documents are cached. The default directory is `<cacheDir>/materialize_pdf_cache`.
 */
class AndroidPdfCacheStore(
  context: Context,
  private val directory: File = File(context.applicationContext.cacheDir, "materialize_pdf_cache"),
  private val fileNameForIdentifier: (String) -> String = { identifier ->
    PdfCacheKey.document(identifier)
  },
) : PdfCacheStore {
  override suspend fun cachedPathFor(identifier: String): String? {
    val file = fileFor(identifier)
    return if (file.isFile && file.canRead()) file.absolutePath else null
  }

  override suspend fun read(identifier: String): PdfCacheReadResult {
    val file = fileFor(identifier)
    if (!file.exists()) return PdfCacheReadResult.Miss
    if (!file.isFile || !file.canRead()) {
      return PdfCacheReadResult.Failure(
        MaterializeError.CacheReadFailed(
          message = "Cached PDF is not readable",
        )
      )
    }

    return PdfCacheReadResult.CachedPath(
      path = file.absolutePath,
      identifier = identifier,
    )
  }

  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult {
    return try {
      if (!directory.exists() && !directory.mkdirs()) {
        return PdfCacheWriteResult.Failure(
          MaterializeError.CacheWriteFailed(
            message = "Unable to create PDF cache directory",
          )
        )
      }

      val target = fileFor(identifier)
      val temp = File(directory, "${target.name}.tmp-${System.nanoTime()}")
      temp.outputStream().use { output -> output.write(bytes) }

      if (target.exists() && !target.delete()) {
        temp.delete()
        return PdfCacheWriteResult.Failure(
          MaterializeError.CacheWriteFailed(
            message = "Unable to replace cached PDF",
          )
        )
      }

      if (!temp.renameTo(target)) {
        temp.delete()
        return PdfCacheWriteResult.Failure(
          MaterializeError.CacheWriteFailed(
            message = "Unable to commit cached PDF",
          )
        )
      }

      PdfCacheWriteResult.Success(path = target.absolutePath)
    } catch (e: IOException) {
      PdfCacheWriteResult.Failure(
        MaterializeError.CacheWriteFailed(
          message = "Unable to write cached PDF",
          cause = e,
        )
      )
    } catch (e: SecurityException) {
      PdfCacheWriteResult.Failure(
        MaterializeError.PermissionDenied(
          message = "Permission denied while writing cached PDF",
          cause = e,
        )
      )
    }
  }

  private fun fileFor(identifier: String): File {
    val safeName = fileNameForIdentifier(identifier).ifBlank { PdfCacheKey.document(identifier) }
    return File(directory, safeName)
  }
}
