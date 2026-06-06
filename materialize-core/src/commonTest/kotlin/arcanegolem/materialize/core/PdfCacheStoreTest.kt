package arcanegolem.materialize.core

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PdfCacheStoreTest {
  @Test
  fun memoryCacheReturnsCopiedBytes() {
    runBlocking {
      val cache = MemoryPdfCacheStore()
      val bytes = byteArrayOf(1, 2, 3)

      cache.write("doc", bytes)
      bytes[0] = 9

      val read = cache.read("doc")

      assertIs<PdfCacheReadResult.Bytes>(read)
      assertEquals(1, read.bytes[0])
    }
  }

  @Test
  fun loaderUsesCachedBytesBeforeSourceBytes() {
    runBlocking {
      val cache = MemoryPdfCacheStore()
      cache.write("doc", byteArrayOf(7, 8, 9))
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(store = cache),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(1, 2, 3),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Bytes>(result)
      assertEquals(7, result.bytes[0])
    }
  }

  @Test
  fun loaderReturnsCachedPathReadHitBeforeSourceBytes() {
    runBlocking {
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(store = PathReadCacheStore),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(1, 2, 3),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.CachedPath>(result)
      assertEquals("/cache/doc.pdf", result.path)
    }
  }

  @Test
  fun loaderReturnsCachedPathFromPathProbeAfterReadMiss() {
    runBlocking {
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(store = PathProbeCacheStore),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(1, 2, 3),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.CachedPath>(result)
      assertEquals("/cache/probed-doc.pdf", result.path)
    }
  }

  @Test
  fun disabledReadSkipsCachedPathProbe() {
    runBlocking {
      val cache = CountingPathProbeCacheStore()
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(
          store = cache,
          readEnabled = false,
        ),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(1),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Bytes>(result)
      assertEquals(0, cache.pathProbeCount)
    }
  }

  @Test
  fun loaderWritesSourceBytesToCacheOnMiss() {
    runBlocking {
      val cache = MemoryPdfCacheStore()
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(store = cache),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(4, 5, 6),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Bytes>(result)
      val read = cache.read("doc")
      assertIs<PdfCacheReadResult.Bytes>(read)
      assertEquals(4, read.bytes[0])
    }
  }

  @Test
  fun disabledWriteSkipsStoreWrite() {
    runBlocking {
      val cache = CountingWriteCacheStore()
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(
          store = cache,
          writeEnabled = false,
        ),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(4, 5, 6),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Bytes>(result)
      assertEquals(0, cache.writeCount)
    }
  }

  @Test
  fun memoryCacheClearRemovesStoredBytes() {
    runBlocking {
      val cache = MemoryPdfCacheStore()
      cache.write("doc", byteArrayOf(1))

      cache.clear()

      assertEquals(PdfCacheReadResult.Miss, cache.read("doc"))
    }
  }

  @Test
  fun disabledCacheSkipsReadAndWrite() {
    runBlocking {
      val cache = MemoryPdfCacheStore()
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions.Disabled.copy(store = cache),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(4, 5, 6),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Bytes>(result)
      assertEquals(PdfCacheReadResult.Miss, cache.read("doc"))
    }
  }

  @Test
  fun nonStrictReadFailureFallsBackToSource() {
    runBlocking {
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(
          store = FailingReadCacheStore,
          failOnReadError = false,
        ),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(1),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Bytes>(result)
      assertEquals(1, result.bytes[0])
    }
  }

  @Test
  fun strictReadFailureReturnsCacheError() {
    runBlocking {
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(
          store = FailingReadCacheStore,
          failOnReadError = true,
        ),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(1),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Failure>(result)
      assertIs<MaterializeError.CacheReadFailed>(result.error)
    }
  }

  @Test
  fun nonStrictWriteFailureReturnsLoadedBytes() {
    runBlocking {
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(
          store = FailingWriteCacheStore,
          failOnWriteError = false,
        ),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(2),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Bytes>(result)
      assertNull(result.cachePath)
    }
  }

  @Test
  fun strictWriteFailureReturnsCacheError() {
    runBlocking {
      val loader = KtorPdfDocumentLoader(
        cacheOptions = PdfCacheOptions(
          store = FailingWriteCacheStore,
          failOnWriteError = true,
        ),
      )

      val result = loader.load(
        PdfDocumentSource.Bytes(
          bytes = byteArrayOf(2),
          identifier = "doc",
        )
      )

      assertIs<PdfLoadResult.Failure>(result)
      assertIs<MaterializeError.CacheWriteFailed>(result.error)
    }
  }
}

private object FailingReadCacheStore : PdfCacheStore {
  override suspend fun read(identifier: String): PdfCacheReadResult =
    PdfCacheReadResult.Failure(
      MaterializeError.CacheReadFailed("read failed"),
    )

  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult =
    PdfCacheWriteResult.Success()
}

private object FailingWriteCacheStore : PdfCacheStore {
  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult =
    PdfCacheWriteResult.Failure(
      MaterializeError.CacheWriteFailed("write failed"),
    )
}

private object PathReadCacheStore : PdfCacheStore {
  override suspend fun read(identifier: String): PdfCacheReadResult =
    PdfCacheReadResult.CachedPath(
      path = "/cache/$identifier.pdf",
      identifier = identifier,
    )

  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult =
    PdfCacheWriteResult.Success()
}

private object PathProbeCacheStore : PdfCacheStore {
  override suspend fun cachedPathFor(identifier: String): String = "/cache/probed-$identifier.pdf"

  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult =
    PdfCacheWriteResult.Success()
}

private class CountingPathProbeCacheStore : PdfCacheStore {
  var pathProbeCount: Int = 0
    private set

  override suspend fun cachedPathFor(identifier: String): String? {
    pathProbeCount += 1
    return "/cache/probed-$identifier.pdf"
  }

  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult =
    PdfCacheWriteResult.Success()
}

private class CountingWriteCacheStore : PdfCacheStore {
  var writeCount: Int = 0
    private set

  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult {
    writeCount += 1
    return PdfCacheWriteResult.Success()
  }
}
