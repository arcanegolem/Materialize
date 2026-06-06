package arcanegolem.materialize.android

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.core.PdfPageRect
import arcanegolem.materialize.core.PdfPageRenderRequest
import arcanegolem.materialize.core.PdfPageTileRequest
import arcanegolem.materialize.core.PdfRenderResult
import arcanegolem.materialize.providers.PdfProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidPdfDocumentInteractorTest {
  @Test
  fun rendersTileWithRequestedOutputSize() = runBlocking {
    val document = openDocument("tile-test")

    try {
      val pageInfo = document.pageInfo(0) ?: error("Missing first page")
      val result = document.renderTile(
        PdfPageTileRequest(
          pageIndex = 0,
          sourceRect = PdfPageRect(
            left = 0f,
            top = 0f,
            right = pageInfo.widthPx / 2f,
            bottom = pageInfo.heightPx / 2f,
          ),
          outputWidthPx = 128,
          outputHeightPx = 192,
        )
      )

      assertTrue(result is PdfRenderResult.Success<Bitmap>)
      val bitmap = (result as PdfRenderResult.Success).image
      assertEquals(128, bitmap.width)
      assertEquals(192, bitmap.height)
    } finally {
      document.close()
    }
  }

  @Test
  fun closingDocumentIsIdempotentAndKeepsCachedPageCountSafe() = runBlocking {
    val document = openDocument("close-test")
    val pageCount = document.pageCount

    assertTrue(!document.isClosed)

    document.close()
    document.close()

    assertTrue(document.isClosed)
    assertEquals(pageCount, document.pageCount)
    assertNull(document.pageInfo(0))
  }

  @Test
  fun renderingAfterCloseReturnsSourceUnavailable() = runBlocking {
    val document = openDocument("render-after-close-test")
    document.close()

    val result = document.renderPage(PdfPageRenderRequest(pageIndex = 0, scale = 1))

    assertTrue(result is PdfRenderResult.Failure)
    val error = (result as PdfRenderResult.Failure).error
    assertTrue(error is MaterializeError.SourceUnavailable)
    assertEquals("PDF document session is closed", error.message)
  }

  @Test
  fun invalidTileRequestReturnsRenderFailedWithoutThrowing() = runBlocking {
    val document = openDocument("invalid-tile-test")

    try {
      val result = document.renderTile(
        PdfPageTileRequest(
          pageIndex = 0,
          sourceRect = PdfPageRect(left = 0f, top = 0f, right = 0f, bottom = 10f),
          outputWidthPx = 128,
          outputHeightPx = 128,
        )
      )

      assertTrue(result is PdfRenderResult.Failure)
      assertTrue((result as PdfRenderResult.Failure).error is MaterializeError.RenderFailed)
    } finally {
      document.close()
    }
  }

  @Test
  fun closeCanRaceWithRenderWithoutEscapingException() = runBlocking {
    val document = openDocument("close-race-test")
    val render = async(Dispatchers.Default) {
      document.renderPage(PdfPageRenderRequest(pageIndex = 0, scale = 2))
    }

    document.close()
    val result = render.await()

    assertTrue(result is PdfRenderResult.Success<Bitmap> || result is PdfRenderResult.Failure)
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
}
