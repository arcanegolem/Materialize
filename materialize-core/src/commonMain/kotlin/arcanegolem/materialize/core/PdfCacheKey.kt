package arcanegolem.materialize.core

/**
 * Stable cache-key helpers for document and page artifacts.
 *
 * Identifiers may come from URLs, file names, or app domain IDs. These helpers sanitize unsafe
 * characters so the resulting keys can be used safely by filesystem-backed caches.
 */
object PdfCacheKey {
  private val unsafeCharacters = Regex("[^A-Za-z0-9._-]")

  /**
   * Sanitizes a document identifier.
   */
  fun document(identifier: String): String {
    val sanitized = identifier.trim()
      .replace(unsafeCharacters, "_")
      .trim('_')

    return sanitized.ifEmpty { "document" }
  }

  /**
   * Builds a stable page cache key for [pageIndex] within [identifier].
   */
  fun page(identifier: String, pageIndex: Int): String {
    return "${document(identifier)}::page::$pageIndex"
  }
}
