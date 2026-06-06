@file:OptIn(MaterializeExperimentalApi::class)

package arcanegolem.materialize.viewer

import arcanegolem.materialize.core.MaterializeExperimentalApi
import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.core.PdfPageRect
import arcanegolem.materialize.core.PdfPageTileRequest
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Configuration for the tiled lazy PDF viewer.
 *
 * Example:
 *
 * ```kotlin
 * PdfLazyViewerConfig(
 *   minZoom = 1f,
 *   maxZoom = 6f,
 *   tileActivationRenderScale = 3,
 *   tileSizeSourcePx = 512,
 *   pageCacheMaxPixels = 24_000_000,
 *   tileCacheMaxPixels = 48_000_000,
 * )
 * ```
 *
 * @param minZoom Minimum interactive zoom. Values below `1f` are coerced to `1f`.
 * @param maxZoom Maximum interactive zoom.
 * @param maxRenderScale Maximum render scale requested from the PDF backend.
 * @param fullPageMaxRenderScale Maximum full-page render scale. High zooms should prefer tiles.
 * @param tileActivationRenderScale Render-scale bucket at which high-resolution tiles are requested.
 * @param tileSizeSourcePx Tile size in PDF page source pixels.
 * @param sourcePaddingScreenPx Extra visible-area padding, in screen pixels, included in tile requests.
 * @param neighborPageCount Number of pages before and after visible pages to pre-render.
 * @param tilePrefetchViewportCount Number of extra viewport heights to include above and below visible tiles.
 * @param pageCacheMaxPixels Full-page bitmap cache budget.
 * @param tileCacheMaxPixels Tile bitmap cache budget.
 * @param pageColorMode Predefined page color treatment, such as [PdfPageColorMode.Night].
 */
data class PdfLazyViewerConfig(
  val minZoom: Float = 1f,
  val maxZoom: Float = 6f,
  val maxRenderScale: Int = 4,
  val fullPageMaxRenderScale: Int = 2,
  val tileActivationRenderScale: Int = 3,
  val tileSizeSourcePx: Int = 512,
  val sourcePaddingScreenPx: Float = 96f,
  val neighborPageCount: Int = 1,
  val tilePrefetchViewportCount: Int = 1,
  val pageCacheMaxPixels: Int = 24_000_000,
  val tileCacheMaxPixels: Int = 48_000_000,
  val pageColorMode: PdfPageColorMode = PdfPageColorMode.Normal,
) {
  internal val safeMinZoom: Float = minZoom.coerceAtLeast(1f)
  internal val safeMaxZoom: Float = maxZoom.coerceAtLeast(safeMinZoom)
  internal val safeMaxRenderScale: Int = maxRenderScale.coerceAtLeast(1)
  internal val safeFullPageMaxRenderScale: Int = fullPageMaxRenderScale
    .coerceAtLeast(1)
    .coerceAtMost(safeMaxRenderScale)
  internal val safeTileActivationRenderScale: Int = tileActivationRenderScale
    .coerceAtLeast(1)
    .coerceAtMost(safeMaxRenderScale)
  internal val safeTileSizeSourcePx: Int = tileSizeSourcePx.coerceAtLeast(64)
  internal val safeNeighborPageCount: Int = neighborPageCount.coerceAtLeast(0)
  internal val safeTilePrefetchViewportCount: Int = tilePrefetchViewportCount.coerceAtLeast(0)
}

/**
 * Runtime state for custom controls around `PdfLazyColumnViewer`.
 *
 * @property zoom Current interactive zoom.
 * @property renderScale Current render-scale bucket.
 * @property cachedPages Number of full-page bitmaps currently cached.
 * @property cachedTiles Number of high-resolution tiles currently cached.
 * @property pageCount Number of pages known by the viewer.
 */
data class PdfLazyViewerMetrics(
  val zoom: Float,
  val renderScale: Int,
  val cachedPages: Int,
  val cachedTiles: Int,
  val pageCount: Int,
)

/**
 * Stable cache key for a rendered full page.
 *
 * @param pageIndex Zero-based page index.
 * @param renderScale Scale used when rendering the full page.
 */
@MaterializeExperimentalApi
data class PdfRenderedPageKey(
  val pageIndex: Int,
  val renderScale: Int,
)

/**
 * Stable cache key for a rendered page tile.
 *
 * @param pageIndex Zero-based page index.
 * @param renderScale Scale used when rendering the tile.
 * @param sourceRect Source rectangle in PDF page coordinates.
 * @param outputWidthPx Rendered bitmap width.
 * @param outputHeightPx Rendered bitmap height.
 */
@MaterializeExperimentalApi
data class PdfRenderedTileKey(
  val pageIndex: Int,
  val renderScale: Int,
  val sourceRect: PdfPageRect,
  val outputWidthPx: Int,
  val outputHeightPx: Int,
)

/**
 * Visible lazy-list item geometry for a PDF page.
 *
 * @param pageIndex Zero-based page index.
 * @param itemOffsetPx Item top relative to the lazy-list viewport.
 * @param itemSizePx Item height in screen pixels.
 */
@MaterializeExperimentalApi
data class PdfVisiblePageItem(
  val pageIndex: Int,
  val itemOffsetPx: Int,
  val itemSizePx: Int,
)

/**
 * Tile render priority used by the lazy viewer scheduler.
 */
@MaterializeExperimentalApi
enum class PdfTileRenderPriority {
  /**
   * Tile intersects the current viewport and should render before speculative work.
   */
  Visible,

  /**
   * Tile is outside the current viewport but inside the configured prefetch window.
   */
  Prefetch,
}

/**
 * Tile request with scheduler priority.
 *
 * @param request Tile render request.
 * @param priority Priority assigned by viewport scheduling.
 */
@MaterializeExperimentalApi
data class PdfPrioritizedTileRequest(
  val request: PdfPageTileRequest,
  val priority: PdfTileRenderPriority,
)

/**
 * Calculates the render-scale bucket for a zoom level.
 *
 * @param zoom Current viewer zoom.
 * @param maxRenderScale Maximum render scale.
 */
@MaterializeExperimentalApi
fun pdfLazyViewerRenderScale(
  zoom: Float,
  maxRenderScale: Int = 4,
): Int {
  return ceil(zoom.coerceAtLeast(1f))
    .toInt()
    .coerceIn(1, maxRenderScale.coerceAtLeast(1))
}

/**
 * Expands the visible page set with neighboring pages for pre-rendering.
 *
 * @param visiblePages Visible zero-based page indexes.
 * @param pageCount Total page count.
 * @param neighborPageCount Number of pages to include before and after each visible page.
 */
@MaterializeExperimentalApi
fun neighboringPdfPages(
  visiblePages: List<Int>,
  pageCount: Int,
  neighborPageCount: Int = 1,
): List<Int> {
  if (pageCount <= 0) return emptyList()
  val safeNeighbors = neighborPageCount.coerceAtLeast(0)

  return visiblePages
    .flatMap { pageIndex -> (pageIndex - safeNeighbors)..(pageIndex + safeNeighbors) }
    .filter { it in 0 until pageCount }
    .distinct()
}

/**
 * Keeps the horizontal pinch centroid anchored when changing zoom.
 *
 * @param viewportWidthPx Viewer width in screen pixels.
 * @param centroidX Gesture centroid X in screen pixels.
 * @param previousZoom Previous zoom.
 * @param nextZoom New zoom.
 * @param previousOffsetPx Previous horizontal pan offset.
 * @param panX Gesture pan delta.
 */
@MaterializeExperimentalApi
fun calculatePdfZoomedHorizontalOffset(
  viewportWidthPx: Int,
  centroidX: Float,
  previousZoom: Float,
  nextZoom: Float,
  previousOffsetPx: Float,
  panX: Float,
): Float {
  if (viewportWidthPx <= 0 || nextZoom <= 1f) return 0f

  val safePreviousZoom = previousZoom.coerceAtLeast(1f)
  val safeNextZoom = nextZoom.coerceAtLeast(1f)
  val viewportWidth = viewportWidthPx.toFloat()
  val previousLeft = ((viewportWidth - viewportWidth * safePreviousZoom) / 2f) + previousOffsetPx
  val anchorBaseX = (centroidX - previousLeft) / safePreviousZoom
  val nextLeftWithoutOffset = (viewportWidth - viewportWidth * safeNextZoom) / 2f
  val desiredNextLeft = centroidX - anchorBaseX * safeNextZoom + panX
  val maxOffset = maxPdfHorizontalOffset(viewportWidthPx = viewportWidthPx, zoom = safeNextZoom)

  return (desiredNextLeft - nextLeftWithoutOffset).coerceIn(-maxOffset, maxOffset)
}

/**
 * Calculates vertical scroll delta needed to keep the pinch centroid anchored.
 *
 * @param firstVisibleItemScrollOffsetPx Current first visible item scroll offset.
 * @param centroidY Gesture centroid Y in screen pixels.
 * @param previousZoom Previous zoom.
 * @param nextZoom New zoom.
 * @param panY Gesture pan delta.
 */
@MaterializeExperimentalApi
fun calculatePdfZoomScrollDelta(
  firstVisibleItemScrollOffsetPx: Int,
  centroidY: Float,
  previousZoom: Float,
  nextZoom: Float,
  panY: Float,
): Float {
  val safePreviousZoom = previousZoom.coerceAtLeast(1f)
  val safeNextZoom = nextZoom.coerceAtLeast(1f)
  val zoomRatio = safeNextZoom / safePreviousZoom
  return (firstVisibleItemScrollOffsetPx + centroidY) * (zoomRatio - 1f) - panY
}

/**
 * Maximum horizontal pan offset for a zoomed page fitted to the viewport width.
 *
 * @param viewportWidthPx Viewer width in screen pixels.
 * @param zoom Current zoom.
 */
@MaterializeExperimentalApi
fun maxPdfHorizontalOffset(
  viewportWidthPx: Int,
  zoom: Float,
): Float {
  if (viewportWidthPx <= 0 || zoom <= 1f) return 0f
  return viewportWidthPx * (zoom - 1f) / 2f
}

/**
 * Builds all high-resolution tile requests intersecting the visible and prefetched viewport area.
 *
 * @param pageInfo Page metadata.
 * @param itemOffsetPx Page item top relative to viewport.
 * @param itemSizePx Page item height in screen pixels.
 * @param viewportStartOffsetPx Lazy-list viewport start offset.
 * @param viewportEndOffsetPx Lazy-list viewport end offset.
 * @param viewportWidthPx Viewer width in screen pixels.
 * @param zoom Current zoom.
 * @param horizontalOffsetPx Current horizontal pan offset.
 * @param renderScale Tile render scale.
 * @param tileSizeSourcePx Tile size in PDF source pixels.
 * @param sourcePaddingScreenPx Extra visible-area padding, in screen pixels.
 * @param prefetchViewportCount Number of viewport heights to include above and below.
 */
@MaterializeExperimentalApi
fun buildVisiblePdfTileRequestsForViewport(
  pageInfo: PdfPageInfo,
  itemOffsetPx: Int,
  itemSizePx: Int,
  viewportStartOffsetPx: Int,
  viewportEndOffsetPx: Int,
  viewportWidthPx: Int,
  zoom: Float,
  horizontalOffsetPx: Float,
  renderScale: Int,
  tileSizeSourcePx: Int = 512,
  sourcePaddingScreenPx: Float = 96f,
  prefetchViewportCount: Int = 0,
): List<PdfPageTileRequest> {
  if (viewportWidthPx <= 0 || itemSizePx <= 0 || renderScale <= 0) return emptyList()

  val viewportHeight = (viewportEndOffsetPx - viewportStartOffsetPx).coerceAtLeast(0)
  val prefetchPadding = viewportHeight * prefetchViewportCount.coerceAtLeast(0)
  val visibleTopInItem = (maxOf(itemOffsetPx, viewportStartOffsetPx - prefetchPadding) - itemOffsetPx)
    .coerceAtLeast(0)
  val visibleBottomInItem = (minOf(itemOffsetPx + itemSizePx, viewportEndOffsetPx + prefetchPadding) - itemOffsetPx)
    .coerceAtMost(itemSizePx)

  if (visibleBottomInItem <= visibleTopInItem) return emptyList()

  val fitScale = viewportWidthPx.toFloat() / pageInfo.widthPx
  val pageScale = fitScale * zoom.coerceAtLeast(1f)
  val pageWidthScreenPx = pageInfo.widthPx * pageScale
  val pageLeftInViewport = ((viewportWidthPx - pageWidthScreenPx) / 2f) + horizontalOffsetPx
  val visibleLeftOnPageScreen = (-pageLeftInViewport).coerceIn(0f, pageWidthScreenPx)
  val visibleRightOnPageScreen = (viewportWidthPx - pageLeftInViewport).coerceIn(0f, pageWidthScreenPx)

  if (visibleRightOnPageScreen <= visibleLeftOnPageScreen) return emptyList()

  val sourcePadding = sourcePaddingScreenPx / pageScale
  val sourceRect = PdfPageRect(
    left = (visibleLeftOnPageScreen / pageScale) - sourcePadding,
    top = (visibleTopInItem / pageScale) - sourcePadding,
    right = (visibleRightOnPageScreen / pageScale) + sourcePadding,
    bottom = (visibleBottomInItem / pageScale) + sourcePadding,
  ).clampTo(pageInfo)

  if (!sourceRect.isValid()) return emptyList()

  val safeTileSize = tileSizeSourcePx.coerceAtLeast(64)
  val leftTile = floor(sourceRect.left / safeTileSize).toInt()
  val rightTile = floor((sourceRect.right - 0.001f) / safeTileSize).toInt()
  val topTile = floor(sourceRect.top / safeTileSize).toInt()
  val bottomTile = floor((sourceRect.bottom - 0.001f) / safeTileSize).toInt()

  return buildList {
    for (tileY in topTile..bottomTile) {
      for (tileX in leftTile..rightTile) {
        val tileRect = PdfPageRect(
          left = tileX * safeTileSize.toFloat(),
          top = tileY * safeTileSize.toFloat(),
          right = (tileX + 1) * safeTileSize.toFloat(),
          bottom = (tileY + 1) * safeTileSize.toFloat(),
        ).clampTo(pageInfo)

        if (tileRect.isValid()) {
          add(
            PdfPageTileRequest(
              pageIndex = pageInfo.pageIndex,
              sourceRect = tileRect,
              outputWidthPx = (tileRect.width * renderScale).roundToInt().coerceAtLeast(1),
              outputHeightPx = (tileRect.height * renderScale).roundToInt().coerceAtLeast(1),
            )
          )
        }
      }
    }
  }
}

/**
 * Builds a visible-first tile render queue.
 *
 * The returned list preserves the original order within each priority group, keeps visible requests
 * before prefetch requests, and removes duplicates already covered by the visible set.
 *
 * @param visibleRequests Tile requests intersecting the active viewport.
 * @param prefetchedRequests Tile requests from the active viewport plus prefetch window.
 */
@MaterializeExperimentalApi
fun prioritizePdfTileRequests(
  visibleRequests: List<PdfPageTileRequest>,
  prefetchedRequests: List<PdfPageTileRequest>,
): List<PdfPrioritizedTileRequest> {
  val visibleKeys = visibleRequests.toSet()
  return buildList {
    visibleRequests.distinct().forEach { request ->
      add(PdfPrioritizedTileRequest(request = request, priority = PdfTileRenderPriority.Visible))
    }
    prefetchedRequests.distinct().forEach { request ->
      if (!visibleKeys.contains(request)) {
        add(PdfPrioritizedTileRequest(request = request, priority = PdfTileRenderPriority.Prefetch))
      }
    }
  }
}

/**
 * Pixel-budgeted least-recently-used cache model.
 *
 * This stores cache accounting only. UI layers own the actual platform bitmap objects and remove
 * them in the eviction callback.
 *
 * @param maxPixels Maximum accumulated pixels before eldest entries are evicted.
 */
@MaterializeExperimentalApi
class PdfPixelBudgetCache<Key>(
  private val maxPixels: Int,
) {
  private val entries = mutableMapOf<Key, Int>()
  private val order = mutableListOf<Key>()
  var totalPixels: Int = 0
    private set

  val size: Int
    get() = entries.size

  /**
   * Returns whether [key] is cached and marks it as recently used.
   */
  fun contains(key: Key): Boolean {
    if (!entries.containsKey(key)) return false

    order.remove(key)
    order += key
    return true
  }

  /**
   * Inserts or updates [key], evicting eldest entries until the pixel budget is satisfied.
   *
   * @param key Cache key.
   * @param pixels Pixel cost for this entry.
   * @param onEvict Callback for keys evicted by this insertion.
   */
  fun put(
    key: Key,
    pixels: Int,
    onEvict: (Key) -> Unit,
  ) {
    val safePixels = pixels.coerceAtLeast(0)
    val previousPixels = entries.remove(key)
    if (previousPixels != null) {
      totalPixels -= previousPixels
      order.remove(key)
    }

    entries[key] = safePixels
    order += key
    totalPixels += safePixels

    while (totalPixels > maxPixels && order.isNotEmpty()) {
      val eldestKey = order.removeAt(0)
      val eldestPixels = entries.remove(eldestKey) ?: 0
      totalPixels -= eldestPixels
      onEvict(eldestKey)
    }
  }

  /**
   * Removes all entries and reports each evicted key.
   */
  fun clear(onEvict: (Key) -> Unit) {
    val keys = order.toList()
    entries.clear()
    order.clear()
    totalPixels = 0
    keys.forEach(onEvict)
  }

  /**
   * Removes least-recently-used entries until [maxRemainingPixels] is satisfied.
   *
   * @param maxRemainingPixels Target cache size after trimming.
   * @param onEvict Callback for keys evicted by this trim.
   */
  fun trimTo(
    maxRemainingPixels: Int,
    onEvict: (Key) -> Unit,
  ) {
    val target = maxRemainingPixels.coerceAtLeast(0)
    while (totalPixels > target && order.isNotEmpty()) {
      val eldestKey = order.removeAt(0)
      val eldestPixels = entries.remove(eldestKey) ?: 0
      totalPixels -= eldestPixels
      onEvict(eldestKey)
    }
  }
}

/**
 * Converts a tile render request into a stable rendered-tile cache key.
 *
 * @param renderScale Render scale used for the tile request.
 */
@MaterializeExperimentalApi
fun PdfPageTileRequest.toPdfRenderedTileKey(renderScale: Int): PdfRenderedTileKey {
  return PdfRenderedTileKey(
    pageIndex = pageIndex,
    renderScale = renderScale,
    sourceRect = sourceRect,
    outputWidthPx = outputWidthPx,
    outputHeightPx = outputHeightPx,
  )
}
