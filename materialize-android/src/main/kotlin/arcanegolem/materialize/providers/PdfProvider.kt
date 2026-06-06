package arcanegolem.materialize.providers

import android.net.Uri
import androidx.annotation.RawRes

/**
 * Android-specific source model consumed by [arcanegolem.materialize.android.AndroidPdfDocumentInteractor].
 *
 * Most shared Compose code should use `PdfDocumentSource` and `MaterializePdfViewer` instead. Use this
 * type directly when Android-specific sources such as raw resources or content URIs are required.
 *
 * @property identifier Stable cache key for this document. Change it when the underlying document changes.
 * @property bitmapScale Source-level render scale hint retained for Android source compatibility.
 * Modern Compose primitives use their own viewer configs instead.
 */
sealed class PdfProvider(
  val identifier: String,
  val bitmapScale: Int,
) {
  /**
   * Opens a PDF from in-memory bytes.
   *
   * Example:
   *
   * ```kotlin
   * PdfProvider.BytesProvider(bytes, bitmapScale = 1, identifier = "attachment")
   * ```
   *
   * @param bytes Complete PDF byte array.
   */
  class BytesProvider(
    val bytes: ByteArray,
    bitmapScale: Int,
    identifier: String,
  ) : PdfProvider(identifier, bitmapScale)

  /**
   * Opens a PDF from an Android content or file [Uri].
   *
   * @param uri URI readable by the app process.
   */
  class UriProvider(
    val uri: Uri,
    bitmapScale: Int,
    identifier: String,
  ) : PdfProvider(identifier, bitmapScale)

  /**
   * Opens a PDF from a local filesystem path.
   *
   * Prefer [UriProvider] for Android storage access framework sources.
   *
   * @param path Absolute or app-readable local path.
   */
  class FilePathProvider(
    val path: String,
    bitmapScale: Int,
    identifier: String,
  ) : PdfProvider(identifier, bitmapScale)

  /**
   * Downloads and opens a PDF from [url].
   *
   * @param headers Optional HTTP headers such as authorization.
   */
  class UrlProvider(
    val url: String,
    bitmapScale: Int,
    identifier: String,
    val headers: Map<String, String> = emptyMap(),
  ) : PdfProvider(identifier, bitmapScale)

  /**
   * Opens a PDF from an Android raw resource.
   *
   * @param resId Raw resource identifier, for example `R.raw.sample`.
   */
  class ResProvider(
    @param:RawRes val resId: Int,
    bitmapScale: Int,
    identifier: String,
  ) : PdfProvider(identifier, bitmapScale)

  /**
   * Represents a source that cannot be opened by the Android backend.
   *
   * @param reason Diagnostic message returned as `MaterializeError.UnsupportedDocument`.
   */
  class UnsupportedProvider(
    val reason: String,
    bitmapScale: Int,
    identifier: String,
  ) : PdfProvider(identifier, bitmapScale)
}
