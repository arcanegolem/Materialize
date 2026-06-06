package arcanegolem.materialize.android

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.core.PdfPageRect
import arcanegolem.materialize.core.PdfPageTileRequest
import arcanegolem.materialize.core.PdfRenderResult
import arcanegolem.materialize.core.PdfTileGrid
import arcanegolem.materialize.providers.PdfProvider
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class RendererScreenshotTest {
  @Test
  fun writeRendererScreenshots() = runBlocking {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val outputDir = File(context.getExternalFilesDir(null), "renderer-screenshots")
    outputDir.mkdirs()
    outputDir.listFiles()?.forEach { file -> file.delete() }

    val interactor = AndroidPdfDocumentInteractor(context)
    val opened = interactor.open(
      PdfProvider.ResProvider(
        resId = R.raw.sample_multipage,
        bitmapScale = 1,
        identifier = "renderer-screenshots",
      )
    )

    assertTrue(opened is PdfOpenResult.Success<Bitmap>)
    val document = (opened as PdfOpenResult.Success).document

    try {
      val pageInfo = document.pageInfo(0) ?: error("Missing first page")

      listOf(1, 2, 4).forEach { scale ->
        val result = document.renderTile(
          PdfTileGrid.fullPageRequest(
            pageInfo = pageInfo,
            scale = scale,
          )
        )
        val bitmap = (result as PdfRenderResult.Success).image
        bitmap.writePng(File(outputDir, "page-01-full-render-scale-${scale}x.png"))
      }

      val centerRect = PdfPageRect(
        left = pageInfo.widthPx * 0.25f,
        top = pageInfo.heightPx * 0.25f,
        right = pageInfo.widthPx * 0.75f,
        bottom = pageInfo.heightPx * 0.75f,
      )
      val centerTile = document.renderTile(
        PdfPageTileRequest(
          pageIndex = 0,
          sourceRect = centerRect,
          outputWidthPx = 1_200,
          outputHeightPx = 1_600,
        )
      )
      (centerTile as PdfRenderResult.Success).image.writePng(
        File(outputDir, "page-01-center-tile-zoomed.png")
      )

      val topLeftRect = PdfPageRect(
        left = 0f,
        top = 0f,
        right = pageInfo.widthPx * 0.35f,
        bottom = pageInfo.heightPx * 0.35f,
      )
      val topLeftTile = document.renderTile(
        PdfPageTileRequest(
          pageIndex = 0,
          sourceRect = topLeftRect,
          outputWidthPx = 1_200,
          outputHeightPx = 1_600,
        )
      )
      (topLeftTile as PdfRenderResult.Success).image.writePng(
        File(outputDir, "page-01-top-left-tile-zoomed.png")
      )
    } finally {
      document.close()
    }
  }
}

private fun Bitmap.writePng(file: File) {
  FileOutputStream(file).use { output ->
    compress(Bitmap.CompressFormat.PNG, 100, output)
  }
}
