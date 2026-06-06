package arcanegolem.materialize.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfTileGridTest {
  @Test
  fun fullPageRequestScalesOutputSize() {
    val page = PdfPageInfo(pageIndex = 2, widthPx = 600, heightPx = 800)
    val request = PdfTileGrid.fullPageRequest(pageInfo = page, scale = 3)

    assertEquals(2, request.pageIndex)
    assertEquals(PdfPageRect(0f, 0f, 600f, 800f), request.sourceRect)
    assertEquals(1_800, request.outputWidthPx)
    assertEquals(2_400, request.outputHeightPx)
  }

  @Test
  fun fullPageRequestUsesAtLeastScaleOne() {
    val page = PdfPageInfo(pageIndex = 0, widthPx = 100, heightPx = 200)
    val request = PdfTileGrid.fullPageRequest(pageInfo = page, scale = 0)

    assertEquals(100, request.outputWidthPx)
    assertEquals(200, request.outputHeightPx)
  }

  @Test
  fun rectClampKeepsCoordinatesInsidePage() {
    val page = PdfPageInfo(pageIndex = 0, widthPx = 100, heightPx = 200)
    val rect = PdfPageRect(left = -50f, top = 10f, right = 150f, bottom = 300f)

    assertEquals(PdfPageRect(0f, 10f, 100f, 200f), rect.clampTo(page))
  }

  @Test
  fun invalidRectIsDetected() {
    assertFalse(PdfPageRect(10f, 10f, 10f, 20f).isValid())
    assertFalse(PdfPageRect(10f, 10f, 20f, 10f).isValid())
    assertTrue(PdfPageRect(10f, 10f, 20f, 20f).isValid())
  }

  @Test
  fun fixedSizeTilesCoverPageAndClampEdges() {
    val page = PdfPageInfo(pageIndex = 1, widthPx = 1_000, heightPx = 700)
    val tiles = PdfTileGrid.fixedSizeTiles(
      pageInfo = page,
      tileSizePx = 256,
      renderScale = 1f,
    )

    assertEquals(12, tiles.size)
    assertEquals(PdfPageRect(0f, 0f, 256f, 256f), tiles.first().sourceRect)
    assertEquals(PdfPageRect(768f, 512f, 1_000f, 700f), tiles.last().sourceRect)
    assertEquals(232, tiles.last().outputWidthPx)
    assertEquals(188, tiles.last().outputHeightPx)
  }
}
