package arcanegolem.materialize.android

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfCacheStore
import arcanegolem.materialize.core.PdfCacheWriteResult
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.providers.AndroidPdfCacheStore
import arcanegolem.materialize.providers.PdfProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidPdfProviderSourceTest {
  private val context: Context
    get() = InstrumentationRegistry.getInstrumentation().targetContext

  @Test
  fun uriProviderOpensContentUriBackedByFileProvider() = runBlocking {
    val file = copySamplePdfToCache("uri-provider-sample.pdf")
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file,
    )

    val opened = AndroidPdfDocumentInteractor(context).open(
      PdfProvider.UriProvider(
        uri = uri,
        bitmapScale = 1,
        identifier = "uri-provider-test",
      )
    )

    assertTrue(opened is PdfOpenResult.Success)
    val document = (opened as PdfOpenResult.Success).document
    try {
      assertTrue(document.pageCount > 0)
    } finally {
      document.close()
    }
  }

  @Test
  fun urlProviderOpensPdfFromLocalHttpServer() = runBlocking {
    val identifier = "url-provider-test-${System.nanoTime()}"
    val pdfBytes = context.resources.openRawResource(R.raw.sample_multipage).use { input ->
      input.readBytes()
    }
    LocalPdfHttpServer(pdfBytes = pdfBytes, statusCode = 200).use { server ->
      val opened = AndroidPdfDocumentInteractor(context).open(
        PdfProvider.UrlProvider(
          url = server.url,
          bitmapScale = 1,
          identifier = identifier,
          headers = mapOf("X-Materialize-Test" to "yes"),
        )
      )

      assertTrue(opened is PdfOpenResult.Success)
      val document = (opened as PdfOpenResult.Success).document
      try {
        assertTrue(document.pageCount > 0)
        assertEquals("yes", server.receivedHeader("X-Materialize-Test"))
      } finally {
        document.close()
      }
    }
  }

  @Test
  fun urlProviderMapsHttpFailureToMaterializeError() = runBlocking {
    val identifier = "url-provider-404-test-${System.nanoTime()}"
    LocalPdfHttpServer(pdfBytes = ByteArray(0), statusCode = 404).use { server ->
      val opened = AndroidPdfDocumentInteractor(context).open(
        PdfProvider.UrlProvider(
          url = server.url,
          bitmapScale = 1,
          identifier = identifier,
        )
      )

      assertTrue(opened is PdfOpenResult.Failure)
      assertTrue((opened as PdfOpenResult.Failure).error is MaterializeError.HttpStatus)
    }
  }

  @Test
  fun providerWritesToCustomAndroidCacheDirectory() = runBlocking {
    val identifier = "custom-cache-dir-${System.nanoTime()}"
    val cacheDirectory = File(context.cacheDir, "materialize-custom-cache-$identifier")
    val cacheFileName = "custom-document.pdf"

    val opened = AndroidPdfDocumentInteractor(
      context = context,
      cacheOptions = PdfCacheOptions(
        store = AndroidPdfCacheStore(
          context = context,
          directory = cacheDirectory,
          fileNameForIdentifier = { cacheFileName },
        )
      ),
    ).open(
      PdfProvider.ResProvider(
        resId = R.raw.sample_multipage,
        bitmapScale = 1,
        identifier = identifier,
      )
    )

    assertTrue(opened is PdfOpenResult.Success)
    (opened as PdfOpenResult.Success).document.close()
    assertTrue(File(cacheDirectory, cacheFileName).isFile)
  }

  @Test
  fun urlProviderUsesCacheHitBeforeNetwork() = runBlocking {
    val identifier = "cache-hit-before-network-${System.nanoTime()}"
    val cacheDirectory = File(context.cacheDir, "materialize-cache-hit-$identifier")
    val store = AndroidPdfCacheStore(
      context = context,
      directory = cacheDirectory,
      fileNameForIdentifier = { "cached.pdf" },
    )
    val pdfBytes = context.resources.openRawResource(R.raw.sample_multipage).use { input ->
      input.readBytes()
    }
    store.write(identifier, pdfBytes)

    LocalPdfHttpServer(pdfBytes = ByteArray(0), statusCode = 404).use { server ->
      val opened = AndroidPdfDocumentInteractor(
        context = context,
        cacheOptions = PdfCacheOptions(store = store),
      ).open(
        PdfProvider.UrlProvider(
          url = server.url,
          bitmapScale = 1,
          identifier = identifier,
        )
      )

      assertTrue(opened is PdfOpenResult.Success)
      val document = (opened as PdfOpenResult.Success).document
      try {
        assertTrue(document.pageCount > 0)
      } finally {
        document.close()
      }
    }
  }

  @Test
  fun strictCacheWriteFailureFailsOpen() = runBlocking {
    val opened = AndroidPdfDocumentInteractor(
      context = context,
      cacheOptions = PdfCacheOptions(
        store = FailingAndroidWriteCacheStore,
        failOnWriteError = true,
      ),
    ).open(
      PdfProvider.ResProvider(
        resId = R.raw.sample_multipage,
        bitmapScale = 1,
        identifier = "strict-cache-write-failure",
      )
    )

    assertTrue(opened is PdfOpenResult.Failure)
    assertTrue((opened as PdfOpenResult.Failure).error is MaterializeError.CacheWriteFailed)
  }

  @Test
  fun filePathProviderReportsUnreadablePath() = runBlocking {
    val opened = AndroidPdfDocumentInteractor(context).open(
      PdfProvider.FilePathProvider(
        path = File(context.cacheDir, "missing.pdf").absolutePath,
        bitmapScale = 1,
        identifier = "missing-file-path-test",
      )
    )

    assertTrue(opened is PdfOpenResult.Failure)
    assertTrue((opened as PdfOpenResult.Failure).error is MaterializeError.SourceUnavailable)
  }

  private fun copySamplePdfToCache(name: String): File {
    val output = File(context.cacheDir, name)
    context.resources.openRawResource(R.raw.sample_multipage).use { input ->
      output.outputStream().use { target -> input.copyTo(target) }
    }
    return output
  }
}

private object FailingAndroidWriteCacheStore : PdfCacheStore {
  override suspend fun write(identifier: String, bytes: ByteArray): PdfCacheWriteResult =
    PdfCacheWriteResult.Failure(
      MaterializeError.CacheWriteFailed("intentional cache write failure"),
    )
}

private class LocalPdfHttpServer(
  private val pdfBytes: ByteArray,
  private val statusCode: Int,
) : AutoCloseable {
  private val serverSocket = ServerSocket(0)
  private val stopped = CountDownLatch(1)
  private val headers = mutableMapOf<String, String>()
  private val workerFailure = AtomicReference<Throwable?>()
  @Volatile
  private var closing = false

  private val worker = thread(name = "materialize-local-pdf-server") {
    try {
      serverSocket.accept().use { socket ->
        val request = socket.getInputStream().bufferedReader()
        generateSequence { request.readLine() }
          .takeWhile { line -> line.isNotEmpty() }
          .forEach { line ->
            val separator = line.indexOf(':')
            if (separator > 0) {
              headers[line.substring(0, separator)] = line.substring(separator + 1).trim()
            }
          }

        val responseBody = if (statusCode == 200) pdfBytes else "error".encodeToByteArray()
        val statusText = if (statusCode == 200) "OK" else "Not Found"
        val output = ByteArrayOutputStream().apply {
          write("HTTP/1.1 $statusCode $statusText\r\n".encodeToByteArray())
          write("Content-Type: application/pdf\r\n".encodeToByteArray())
          write("Content-Length: ${responseBody.size}\r\n".encodeToByteArray())
          write("Connection: close\r\n".encodeToByteArray())
          write("\r\n".encodeToByteArray())
          write(responseBody)
        }
        socket.getOutputStream().use { it.write(output.toByteArray()) }
      }
    } catch (error: SocketException) {
      if (!closing) {
        workerFailure.set(error)
      }
    } catch (error: Throwable) {
      workerFailure.set(error)
    } finally {
      stopped.countDown()
    }
  }

  val url: String = "http://127.0.0.1:${serverSocket.localPort}/sample.pdf"

  fun receivedHeader(name: String): String? = headers[name]

  override fun close() {
    closing = true
    serverSocket.close()
    stopped.await(5, TimeUnit.SECONDS)
    worker.join(5_000)
    workerFailure.get()?.let { throw AssertionError("Local PDF HTTP server failed", it) }
  }
}
