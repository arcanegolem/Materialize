package arcanegolem.materialize.android

import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.core.PdfPageRect
import arcanegolem.materialize.core.PdfPageRenderRequest
import arcanegolem.materialize.core.PdfPageTileRequest
import arcanegolem.materialize.core.PdfRenderResult
import arcanegolem.materialize.providers.PdfProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidPdfRendererPerformanceTest {
  @Test
  fun recordsRendererPerformanceSmokeMetrics() = runBlocking {
    val beforeMemoryBytes = usedMemoryBytes()
    val opened = measureSuspend { openDocument("renderer-performance-smoke") }
    val document = opened.value

    try {
      val pageInfo = document.pageInfo(0) ?: error("Missing first page")
      val pageRender = measureSuspend {
        document.renderPage(PdfPageRenderRequest(pageIndex = 0, scale = 2))
      }
      val tileRender = measureSuspend {
        document.renderTile(
          PdfPageTileRequest(
            pageIndex = 0,
            sourceRect = PdfPageRect(
              left = 0f,
              top = 0f,
              right = pageInfo.widthPx / 2f,
              bottom = pageInfo.heightPx / 2f,
            ),
            outputWidthPx = 1024,
            outputHeightPx = 1024,
          )
        )
      }
      val afterMemoryBytes = usedMemoryBytes()

      assertTrue(pageRender.value is PdfRenderResult.Success<Bitmap>)
      assertTrue(tileRender.value is PdfRenderResult.Success<Bitmap>)

      InstrumentationRegistry.getInstrumentation().sendStatus(
        0,
        Bundle().apply {
          putLong("pdf_open_ms", opened.elapsedMs)
          putLong("pdf_full_page_render_ms", pageRender.elapsedMs)
          putLong("pdf_tile_render_ms", tileRender.elapsedMs)
          putLong("pdf_used_memory_delta_bytes", afterMemoryBytes - beforeMemoryBytes)
        }
      )
    } finally {
      document.close()
    }
  }

  private suspend fun openDocument(identifier: String) = when (
    val opened = AndroidPdfDocumentInteractor(InstrumentationRegistry.getInstrumentation().targetContext)
      .open(
        PdfProvider.ResProvider(
          resId = R.raw.sample_multipage,
          bitmapScale = 1,
          identifier = identifier,
        )
      )
  ) {
    is PdfOpenResult.Success -> opened.document
    is PdfOpenResult.Failure -> error("Unable to open test PDF: ${opened.error.message}")
  }

  private suspend fun <T> measureSuspend(block: suspend () -> T): TimedResult<T> {
    val startedAtNanos = SystemClock.elapsedRealtimeNanos()
    val value = block()
    val elapsedMs = (SystemClock.elapsedRealtimeNanos() - startedAtNanos) / 1_000_000
    return TimedResult(value = value, elapsedMs = elapsedMs)
  }

  private fun usedMemoryBytes(): Long {
    val runtime = Runtime.getRuntime()
    return runtime.totalMemory() - runtime.freeMemory()
  }

  private data class TimedResult<T>(
    val value: T,
    val elapsedMs: Long,
  )
}
