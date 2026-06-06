package arcanegolem.materialize.core

/**
 * Shared source description for a PDF document.
 *
 * Use this type from common KMP code when calling common APIs such as
 * `MaterializePdfViewer(source = ...)`. Platform backends decide how each source is opened.
 *
 * Example:
 *
 * ```kotlin
 * val source = PdfDocumentSource.Url(
 *   url = "https://example.com/invoice.pdf",
 *   identifier = "invoice-2026-06",
 *   headers = mapOf("Authorization" to "Bearer token"),
 * )
 * ```
 *
 * @property identifier Stable document identity used for renderer caches and state keys. Use a new
 * identifier when the underlying document contents change.
 */
interface PdfDocumentSource {
  val identifier: String

  /**
   * In-memory PDF bytes.
   *
   * Example:
   *
   * ```kotlin
   * PdfDocumentSource.Bytes(bytes = attachmentBytes, identifier = "attachment")
   * ```
   *
   * @param bytes Complete PDF file bytes.
   * @param identifier Stable document identity.
   */
  data class Bytes(
    val bytes: ByteArray,
    override val identifier: String,
  ) : PdfDocumentSource

  /**
   * Remote PDF URL.
   *
   * Example:
   *
   * ```kotlin
   * PdfDocumentSource.Url(
   *   url = "https://example.com/sample.pdf",
   *   identifier = "sample",
   *   headers = mapOf("Authorization" to "Bearer token"),
   * )
   * ```
   *
   * @param url Absolute HTTP or HTTPS URL.
   * @param identifier Stable document identity.
   * @param headers Optional HTTP headers.
   */
  data class Url(
    val url: String,
    override val identifier: String,
    val headers: Map<String, String> = emptyMap(),
  ) : PdfDocumentSource

  /**
   * Platform-readable file path.
   *
   * File path semantics vary by platform. Android apps should usually prefer content URIs at the app
   * boundary and convert them with the Android backend, while native iOS should prefer
   * security-scoped `URL`s through `MaterializeKit`.
   *
   * @param path Platform-readable local path.
   * @param identifier Stable document identity.
   */
  data class FilePath(
    val path: String,
    override val identifier: String,
  ) : PdfDocumentSource
}
