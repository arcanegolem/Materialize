package arcanegolem.materialize.core

/**
 * Typed failure model used by loaders, renderers, cache stores, and ready-made viewers.
 *
 * Prefer matching on these variants instead of parsing [message]. The message is intended for logs
 * or fallback UI, while [MaterializeErrorPolicy.diagnosticCode] provides stable analytics labels.
 *
 * Example:
 *
 * ```kotlin
 * when (error) {
 *   is MaterializeError.HttpStatus -> showNetworkRetry(error.statusCode)
 *   is MaterializeError.PermissionDenied -> requestFileAgain()
 *   is MaterializeError.PasswordProtectedDocument -> askForPassword()
 *   else -> showGenericError(error.message)
 * }
 * ```
 */
sealed interface MaterializeError {
  /**
   * Human-readable diagnostic message.
   */
  val message: String

  /**
   * Original platform or library exception when one is available.
   */
  val cause: Throwable?

  /**
   * The source could not be opened or no longer exists.
   */
  data class SourceUnavailable(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * The platform denied access to the source.
   */
  data class PermissionDenied(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * Network transport failed before a successful HTTP response was available.
   */
  data class Network(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * HTTP response status did not indicate success.
   */
  data class HttpStatus(
    val statusCode: Int,
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * A document cache write failed.
   */
  data class CacheWriteFailed(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * A document cache read failed.
   */
  data class CacheReadFailed(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * The source type or document feature is not supported by the current backend.
   */
  data class UnsupportedDocument(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * The source looked like a PDF but could not be parsed as a valid document.
   */
  data class CorruptDocument(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * The document requires a password that the current API did not provide.
   */
  data class PasswordProtectedDocument(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * Rendering failed after the document was opened.
   */
  data class RenderFailed(
    val pageIndex: Int? = null,
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * The requested page index is outside `0 until pageCount`.
   */
  data class PageOutOfRange(
    val requestedPageIndex: Int,
    val pageCount: Int,
    override val message: String = "Requested page is outside the document range",
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * The operation was cancelled.
   */
  data class Cancelled(
    override val message: String = "Operation cancelled",
    override val cause: Throwable? = null
  ) : MaterializeError

  /**
   * Fallback for unexpected failures that do not fit a more specific category.
   */
  data class Unknown(
    override val message: String,
    override val cause: Throwable? = null
  ) : MaterializeError
}

/**
 * Shared retry and diagnostics policy for [MaterializeError].
 */
object MaterializeErrorPolicy {
  /**
   * Returns whether retrying the same operation is likely to be useful without user intervention.
   */
  fun isRetryable(error: MaterializeError): Boolean {
    return when (error) {
      is MaterializeError.Network -> true
      is MaterializeError.HttpStatus -> error.statusCode == 408 ||
        error.statusCode == 429 ||
        error.statusCode in 500..599
      is MaterializeError.CacheReadFailed,
      is MaterializeError.CacheWriteFailed,
      is MaterializeError.RenderFailed,
      is MaterializeError.SourceUnavailable,
      is MaterializeError.Unknown -> true
      is MaterializeError.Cancelled,
      is MaterializeError.CorruptDocument,
      is MaterializeError.PageOutOfRange,
      is MaterializeError.PasswordProtectedDocument,
      is MaterializeError.PermissionDenied,
      is MaterializeError.UnsupportedDocument -> false
    }
  }

  /**
   * Stable snake-case diagnostic code for logs, analytics, and tests.
   */
  fun diagnosticCode(error: MaterializeError): String {
    return when (error) {
      is MaterializeError.SourceUnavailable -> "source_unavailable"
      is MaterializeError.PermissionDenied -> "permission_denied"
      is MaterializeError.Network -> "network"
      is MaterializeError.HttpStatus -> "http_${error.statusCode}"
      is MaterializeError.CacheWriteFailed -> "cache_write_failed"
      is MaterializeError.CacheReadFailed -> "cache_read_failed"
      is MaterializeError.UnsupportedDocument -> "unsupported_document"
      is MaterializeError.CorruptDocument -> "corrupt_document"
      is MaterializeError.PasswordProtectedDocument -> "password_protected_document"
      is MaterializeError.RenderFailed -> "render_failed"
      is MaterializeError.PageOutOfRange -> "page_out_of_range"
      is MaterializeError.Cancelled -> "cancelled"
      is MaterializeError.Unknown -> "unknown"
    }
  }
}
