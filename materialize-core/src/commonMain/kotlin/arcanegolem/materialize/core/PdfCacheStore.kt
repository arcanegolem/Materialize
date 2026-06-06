package arcanegolem.materialize.core

/**
 * Common contract for filesystem or database-backed PDF byte caches.
 *
 * Implement this in platform modules when remote PDFs should survive process death or offline use.
 * Implementations can expose bytes, a platform-readable path, or both. Android can open a cached
 * path directly, while common code can consume byte hits without knowing where the cache lives.
 */
interface PdfCacheStore {
  /**
   * Returns a platform-readable cached path for [identifier], or `null` when absent.
   */
  suspend fun cachedPathFor(identifier: String): String? = null

  /**
   * Reads cached bytes for [identifier].
   *
   * Return [PdfCacheReadResult.Miss] when no entry exists. Return
   * [PdfCacheReadResult.CachedPath] when the store can provide a platform-readable file path but not
   * bytes.
   */
  suspend fun read(identifier: String): PdfCacheReadResult = PdfCacheReadResult.Miss

  /**
   * Writes [bytes] for [identifier] and returns the cached platform path.
   */
  suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult
}

/**
 * Optional cache behavior for source loaders and platform source resolvers.
 *
 * By default cache failures are non-fatal: a read failure falls back to the original source, and a
 * write failure still returns the freshly loaded document. Set the strict flags when your app treats
 * cache integrity as part of the document contract.
 *
 * @param store Cache implementation, or `null` to disable persistent cache reads/writes.
 * @param readEnabled Whether the loader should try [PdfCacheStore.read] and
 * [PdfCacheStore.cachedPathFor].
 * @param writeEnabled Whether freshly loaded bytes should be written to [store].
 * @param failOnReadError Whether [PdfCacheReadResult.Failure] should abort the load.
 * @param failOnWriteError Whether [PdfCacheWriteResult.Failure] should abort the load.
 */
data class PdfCacheOptions(
  val store: PdfCacheStore? = null,
  val readEnabled: Boolean = true,
  val writeEnabled: Boolean = true,
  val failOnReadError: Boolean = false,
  val failOnWriteError: Boolean = false,
) {
  companion object {
    /**
     * Disables persistent cache reads and writes.
     */
    val Disabled = PdfCacheOptions(
      store = null,
      readEnabled = false,
      writeEnabled = false,
    )
  }
}

/**
 * Result of reading a cached document.
 */
sealed interface PdfCacheReadResult {
  /**
   * Cached bytes were found.
   */
  data class Bytes(
    val bytes: ByteArray,
    val identifier: String,
  ) : PdfCacheReadResult

  /**
   * A platform-readable cached path was found.
   */
  data class CachedPath(
    val path: String,
    val identifier: String,
  ) : PdfCacheReadResult

  /**
   * No cache entry exists.
   */
  data object Miss : PdfCacheReadResult

  /**
   * Cache read failed.
   */
  data class Failure(val error: MaterializeError) : PdfCacheReadResult
}

/**
 * Result of writing PDF bytes to a cache.
 */
sealed interface PdfCacheWriteResult {
  /**
   * Cache write succeeded.
   */
  data class Success(val path: String? = null) : PdfCacheWriteResult

  /**
   * Cache write failed with a typed Materialize error.
   */
  data class Failure(val error: MaterializeError) : PdfCacheWriteResult
}

/**
 * Common in-memory cache store.
 *
 * This is useful for previews, short-lived KMP sessions, tests, and consumers that want common
 * caching behavior without platform filesystem access. It is not persistent across process death.
 */
class MemoryPdfCacheStore : PdfCacheStore {
  private val entries = mutableMapOf<String, ByteArray>()

  override suspend fun read(identifier: String): PdfCacheReadResult {
    val bytes = entries[PdfCacheKey.document(identifier)] ?: return PdfCacheReadResult.Miss
    return PdfCacheReadResult.Bytes(
      bytes = bytes.copyOf(),
      identifier = identifier,
    )
  }

  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult {
    entries[PdfCacheKey.document(identifier)] = bytes.copyOf()
    return PdfCacheWriteResult.Success()
  }

  /**
   * Removes all cached entries.
   */
  fun clear() {
    entries.clear()
  }
}
