@file:OptIn(arcanegolem.materialize.core.MaterializeExperimentalApi::class)

package arcanegolem.materialize.viewer

import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.core.PdfPageRect
import arcanegolem.materialize.core.PdfPageTileRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PdfLazyViewerModelTest {
  @Test
  fun viewerConfigsDefaultToNormalPageColorMode() {
    assertEquals(PdfPageColorMode.Normal, PdfLazyViewerConfig().pageColorMode)
    assertEquals(PdfPageColorMode.Normal, PdfPagerViewerConfig().pageColorMode)
  }

  @Test
  fun viewerConfigsAcceptNightPageColorMode() {
    assertEquals(
      PdfPageColorMode.Night,
      PdfLazyViewerConfig(pageColorMode = PdfPageColorMode.Night).pageColorMode,
    )
    assertEquals(
      PdfPageColorMode.Night,
      PdfPagerViewerConfig(pageColorMode = PdfPageColorMode.Night).pageColorMode,
    )
  }

  @Test
  fun renderScaleBucketsZoomAndCapsResolution() {
    assertEquals(1, pdfLazyViewerRenderScale(1f))
    assertEquals(2, pdfLazyViewerRenderScale(1.01f))
    assertEquals(3, pdfLazyViewerRenderScale(2.4f))
    assertEquals(4, pdfLazyViewerRenderScale(9f))
  }

  @Test
  fun neighboringPagesAddsConfiguredPagesOnEachSide() {
    assertEquals(listOf(0, 1, 2, 3), neighboringPdfPages(listOf(1, 2), pageCount = 5))
    assertEquals(listOf(0, 1, 2, 3), neighboringPdfPages(listOf(1), pageCount = 5, neighborPageCount = 2))
    assertEquals(emptyList(), neighboringPdfPages(listOf(0), pageCount = 0))
  }

  @Test
  fun pixelBudgetCacheEvictsOldestEntriesOverBudget() {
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
  fun pixelBudgetCacheTrimsLeastRecentlyUsedEntries() {
    val evicted = mutableListOf<String>()
    val cache = PdfPixelBudgetCache<String>(maxPixels = 100)

    cache.put("a", 10, evicted::add)
    cache.put("b", 10, evicted::add)
    cache.put("c", 10, evicted::add)
    cache.contains("a")

    cache.trimTo(maxRemainingPixels = 15, onEvict = evicted::add)

    assertEquals(listOf("b", "c"), evicted)
    assertEquals(10, cache.totalPixels)
    assertTrue(cache.contains("a"))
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
  fun visibleTileRequestsCoverViewportWithSourceAlignedTiles() {
    val requests = buildVisiblePdfTileRequestsForViewport(
      pageInfo = PdfPageInfo(pageIndex = 0, widthPx = 1000, heightPx = 2000),
      itemOffsetPx = 0,
      itemSizePx = 2000,
      viewportStartOffsetPx = 0,
      viewportEndOffsetPx = 1000,
      viewportWidthPx = 1000,
      zoom = 2f,
      horizontalOffsetPx = 0f,
      renderScale = 3,
      tileSizeSourcePx = 256,
      sourcePaddingScreenPx = 0f,
    )

    assertEquals(6, requests.size)
    assertTrue(requests.all { it.pageIndex == 0 })
    assertTrue(requests.any { it.sourceRect.left == 256f && it.sourceRect.top == 0f })
    assertTrue(requests.any { it.sourceRect.right == 768f && it.sourceRect.bottom == 512f })
  }

  @Test
  fun visibleTileRequestsIncludeVerticalPrefetch() {
    val noPrefetch = buildVisiblePdfTileRequestsForViewport(
      pageInfo = PdfPageInfo(pageIndex = 0, widthPx = 1000, heightPx = 3000),
      itemOffsetPx = 0,
      itemSizePx = 3000,
      viewportStartOffsetPx = 0,
      viewportEndOffsetPx = 500,
      viewportWidthPx = 1000,
      zoom = 1f,
      horizontalOffsetPx = 0f,
      renderScale = 3,
      tileSizeSourcePx = 500,
      sourcePaddingScreenPx = 0f,
      prefetchViewportCount = 0,
    )
    val prefetched = buildVisiblePdfTileRequestsForViewport(
      pageInfo = PdfPageInfo(pageIndex = 0, widthPx = 1000, heightPx = 3000),
      itemOffsetPx = 0,
      itemSizePx = 3000,
      viewportStartOffsetPx = 0,
      viewportEndOffsetPx = 500,
      viewportWidthPx = 1000,
      zoom = 1f,
      horizontalOffsetPx = 0f,
      renderScale = 3,
      tileSizeSourcePx = 500,
      sourcePaddingScreenPx = 0f,
      prefetchViewportCount = 1,
    )

    assertTrue(prefetched.size > noPrefetch.size)
  }

  @Test
  fun prioritizedTileRequestsRenderVisibleTilesBeforePrefetchTiles() {
    val visible = tileRequest(pageIndex = 0, top = 0f)
    val duplicateVisible = tileRequest(pageIndex = 0, top = 0f)
    val prefetch = tileRequest(pageIndex = 0, top = 512f)

    val queue = prioritizePdfTileRequests(
      visibleRequests = listOf(visible),
      prefetchedRequests = listOf(duplicateVisible, prefetch),
    )

    assertEquals(2, queue.size)
    assertEquals(PdfTileRenderPriority.Visible, queue[0].priority)
    assertEquals(visible, queue[0].request)
    assertEquals(PdfTileRenderPriority.Prefetch, queue[1].priority)
    assertEquals(prefetch, queue[1].request)
  }

  @Test
  fun visibleTileRequestsReturnEmptyWhenPageIsNotVisible() {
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

    assertEquals(null, request)
  }

  @Test
  fun tileRequestBuildsStableRenderedKey() {
    val request = assertNotNull(
      buildVisiblePdfTileRequestsForViewport(
        pageInfo = PdfPageInfo(pageIndex = 2, widthPx = 1000, heightPx = 1000),
        itemOffsetPx = 0,
        itemSizePx = 1000,
        viewportStartOffsetPx = 0,
        viewportEndOffsetPx = 1000,
        viewportWidthPx = 1000,
        zoom = 1f,
        horizontalOffsetPx = 0f,
        renderScale = 2,
      ).firstOrNull()
    )

    val key = request.toPdfRenderedTileKey(renderScale = 2)

    assertEquals(2, key.pageIndex)
    assertEquals(request.sourceRect, key.sourceRect)
    assertEquals(request.outputWidthPx, key.outputWidthPx)
  }
}

private fun tileRequest(
  pageIndex: Int,
  top: Float,
): PdfPageTileRequest {
  return PdfPageTileRequest(
    pageIndex = pageIndex,
    sourceRect = PdfPageRect(
      left = 0f,
      top = top,
      right = 512f,
      bottom = top + 512f,
    ),
    outputWidthPx = 2048,
    outputHeightPx = 2048,
  )
}
