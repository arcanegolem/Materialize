@file:OptIn(arcanegolem.materialize.core.MaterializeExperimentalApi::class)

package arcanegolem.materialize.sample.kmp

import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.viewer.PdfPixelBudgetCache
import arcanegolem.materialize.viewer.buildVisiblePdfTileRequestsForViewport
import arcanegolem.materialize.viewer.calculatePdfZoomScrollDelta
import arcanegolem.materialize.viewer.calculatePdfZoomedHorizontalOffset
import arcanegolem.materialize.viewer.neighboringPdfPages
import arcanegolem.materialize.viewer.pdfLazyViewerRenderScale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PdfDemoControllerTest {
  @Test
  fun buildTileRequestUsesNormalizedFractions() {
    val state = PdfDemoState(
      pageInfo = PdfPageInfo(pageIndex = 2, widthPx = 1000, heightPx = 2000),
      pageIndex = 2,
      sourceLeftFraction = 0.5f,
      sourceTopFraction = 0.25f,
      sourceWidthFraction = 0.4f,
      sourceHeightFraction = 0.5f,
      outputWidthPx = 700,
      outputHeightPx = 900,
    )

    val request = assertNotNull(state.buildTileRequest())

    assertEquals(2, request.pageIndex)
    assertEquals(300f, request.sourceRect.left)
    assertEquals(250f, request.sourceRect.top)
    assertEquals(700f, request.sourceRect.right)
    assertEquals(1250f, request.sourceRect.bottom)
    assertEquals(700, request.outputWidthPx)
    assertEquals(900, request.outputHeightPx)
  }

  @Test
  fun buildTileGridRequestsUsesCurrentPageInfo() {
    val state = PdfDemoState(
      pageInfo = PdfPageInfo(pageIndex = 1, widthPx = 1000, heightPx = 1000),
      pageIndex = 1,
      tileSizePx = 500,
      tileRenderScale = 1f,
    )

    val requests = state.buildTileGridRequests()

    assertEquals(4, requests.size)
    assertTrue(requests.all { it.pageIndex == 1 })
  }

  @Test
  fun materializeErrorMapsToUiDiagnostics() {
    val error = MaterializeError.HttpStatus(statusCode = 503, message = "Service unavailable")

    val demoError = error.toDemoError()

    assertEquals("http_503", demoError.code)
    assertEquals("Service unavailable", demoError.message)
    assertTrue(demoError.retryable)
  }

  @Test
  fun lazyViewerRenderScaleBucketsZoomAndCapsResolution() {
    assertEquals(1, pdfLazyViewerRenderScale(1f))
    assertEquals(2, pdfLazyViewerRenderScale(1.01f))
    assertEquals(3, pdfLazyViewerRenderScale(2.4f))
    assertEquals(4, pdfLazyViewerRenderScale(9f))
  }

  @Test
  fun neighboringVisiblePagesAddsOnePageOnEachSide() {
    assertEquals(listOf(0, 1, 2, 3), neighboringPdfPages(listOf(1, 2), pageCount = 5))
    assertEquals(listOf(0, 1), neighboringPdfPages(listOf(0), pageCount = 5))
    assertEquals(emptyList(), neighboringPdfPages(listOf(0), pageCount = 0))
  }

  @Test
  fun pixelLruCacheEvictsOldestEntriesOverBudget() {
    val evicted = mutableListOf<String>()
    val cache = PdfPixelBudgetCache<String>(maxPixels = 10)

    cache.put("a", 4, evicted::add)
    cache.put("b", 4, evicted::add)
    cache.put("c", 4, evicted::add)

    assertEquals(listOf("a"), evicted)
    assertEquals(8, cache.totalPixels)
    assertEquals(2, cache.size)
    assertTrue(cache.contains("b"))
    assertTrue(cache.contains("c"))
  }

  @Test
  fun zoomedHorizontalOffsetKeepsCentroidAnchored() {
    val offset = calculatePdfZoomedHorizontalOffset(
      viewportWidthPx = 1000,
      centroidX = 250f,
      previousZoom = 1f,
      nextZoom = 2f,
      previousOffsetPx = 0f,
      panX = 0f,
    )

    assertEquals(250f, offset)
  }

  @Test
  fun zoomedHorizontalOffsetClampsToPageBounds() {
    val offset = calculatePdfZoomedHorizontalOffset(
      viewportWidthPx = 1000,
      centroidX = 0f,
      previousZoom = 1f,
      nextZoom = 4f,
      previousOffsetPx = 0f,
      panX = 10_000f,
    )

    assertEquals(1500f, offset)
  }

  @Test
  fun zoomScrollDeltaKeepsVerticalAnchorStable() {
    val delta = calculatePdfZoomScrollDelta(
      firstVisibleItemScrollOffsetPx = 100,
      centroidY = 200f,
      previousZoom = 1f,
      nextZoom = 2f,
      panY = 25f,
    )

    assertEquals(275f, delta)
  }

  @Test
  fun visibleTileRequestMapsViewportToSourceRect() {
    val request = assertNotNull(
      buildVisiblePdfTileRequestsForViewport(
        pageInfo = PdfPageInfo(pageIndex = 0, widthPx = 1000, heightPx = 2000),
        itemOffsetPx = 0,
        itemSizePx = 2000,
        viewportStartOffsetPx = 0,
        viewportEndOffsetPx = 1000,
        viewportWidthPx = 1000,
        zoom = 2f,
        horizontalOffsetPx = 0f,
        renderScale = 3,
        sourcePaddingScreenPx = 0f,
      ).firstOrNull()
    )

    assertEquals(0, request.pageIndex)
    assertTrue(request.sourceRect.width > 0f)
    assertTrue(request.sourceRect.height > 0f)
    assertTrue(request.outputWidthPx > 0)
    assertTrue(request.outputHeightPx > 0)
  }

  @Test
  fun visibleTileRequestReturnsNullWhenPageIsNotVisible() {
    val request = buildVisiblePdfTileRequestsForViewport(
      pageInfo = PdfPageInfo(pageIndex = 0, widthPx = 1000, heightPx = 2000),
      itemOffsetPx = 2000,
      itemSizePx = 1000,
      viewportStartOffsetPx = 0,
      viewportEndOffsetPx = 1000,
      viewportWidthPx = 1000,
      zoom = 2f,
      horizontalOffsetPx = 0f,
      renderScale = 3,
    ).firstOrNull()

    assertNull(request)
  }
}
