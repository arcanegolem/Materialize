package arcanegolem.materialize.viewer

/**
 * Configuration for pager-based PDF viewers.
 *
 * Pager viewers render full pages for the current page and nearby pages, then apply interactive
 * pinch zoom and pan in Compose. They are best suited for page-by-page readers and proofing custom
 * layouts that consume the headless [arcanegolem.materialize.core.PdfDocumentSession] API.
 *
 * Example:
 *
 * ```kotlin
 * PdfHorizontalPagerViewer(
 *   document = document,
 *   config = PdfPagerViewerConfig(maxZoom = 5f),
 * )
 * ```
 *
 * @param minZoom Minimum interactive zoom. Values below `1f` are coerced to `1f`.
 * @param maxZoom Maximum interactive zoom.
 * @param maxRenderScale Maximum full-page render scale requested from the PDF backend.
 * @param neighborPageCount Number of pages before and after the current page to pre-render.
 * @param pageCacheMaxPixels Full-page bitmap cache budget.
 * @param pageColorMode Predefined page color treatment, such as [PdfPageColorMode.Night].
 */
data class PdfPagerViewerConfig(
  val minZoom: Float = 1f,
  val maxZoom: Float = 6f,
  val maxRenderScale: Int = 4,
  val neighborPageCount: Int = 1,
  val pageCacheMaxPixels: Int = 48_000_000,
  val pageColorMode: PdfPageColorMode = PdfPageColorMode.Normal,
) {
  internal val safeMinZoom: Float = minZoom.coerceAtLeast(1f)
  internal val safeMaxZoom: Float = maxZoom.coerceAtLeast(safeMinZoom)
  internal val safeMaxRenderScale: Int = maxRenderScale.coerceAtLeast(1)
  internal val safeNeighborPageCount: Int = neighborPageCount.coerceAtLeast(0)
}

/**
 * Runtime metrics exposed to pager-viewer status controls.
 *
 * @property pageIndex Zero-based current page index.
 * @property pageCount Total page count known by the viewer.
 * @property zoom Current interactive zoom.
 * @property renderScale Current full-page render scale bucket.
 * @property cachedPages Number of rendered full pages currently cached.
 */
data class PdfPagerViewerMetrics(
  val pageIndex: Int,
  val pageCount: Int,
  val zoom: Float,
  val renderScale: Int,
  val cachedPages: Int,
)
