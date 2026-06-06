package arcanegolem.materialize.core

/**
 * Metadata for a PDF page in renderer page units.
 *
 * @param pageIndex Zero-based page index.
 * @param widthPx Page width as reported by the platform renderer.
 * @param heightPx Page height as reported by the platform renderer.
 */
data class PdfPageInfo(
  val pageIndex: Int,
  val widthPx: Int,
  val heightPx: Int,
)

/**
 * Full-page render request.
 *
 * Example:
 *
 * ```kotlin
 * val result = session.renderPage(PdfPageRenderRequest(pageIndex = 0, scale = 2))
 * ```
 *
 * @param pageIndex Zero-based page index.
 * @param scale Integer output scale. Values below `1` are coerced by helper APIs.
 */
data class PdfPageRenderRequest(
  val pageIndex: Int,
  val scale: Int = 1,
)

/**
 * Rectangle in PDF page coordinate space.
 *
 * Materialize public APIs use a top-left origin for shared viewport math across Android and iOS.
 *
 * Example:
 *
 * ```kotlin
 * val center = PdfPageRect(
 *   left = page.widthPx * 0.25f,
 *   top = page.heightPx * 0.25f,
 *   right = page.widthPx * 0.75f,
 *   bottom = page.heightPx * 0.75f,
 * )
 * ```
 *
 * @param left Left edge in page units.
 * @param top Top edge in page units.
 * @param right Right edge in page units.
 * @param bottom Bottom edge in page units.
 */
data class PdfPageRect(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
) {
  val width: Float
    get() = right - left

  val height: Float
    get() = bottom - top

  fun isValid(): Boolean = width > 0f && height > 0f

  fun clampTo(pageInfo: PdfPageInfo): PdfPageRect {
    return PdfPageRect(
      left = left.coerceIn(0f, pageInfo.widthPx.toFloat()),
      top = top.coerceIn(0f, pageInfo.heightPx.toFloat()),
      right = right.coerceIn(0f, pageInfo.widthPx.toFloat()),
      bottom = bottom.coerceIn(0f, pageInfo.heightPx.toFloat()),
    )
  }

  companion object {
    /**
     * Builds a rectangle covering the whole page.
     *
     * @param pageInfo Page metadata.
     */
    fun fullPage(pageInfo: PdfPageInfo): PdfPageRect {
      return PdfPageRect(
        left = 0f,
        top = 0f,
        right = pageInfo.widthPx.toFloat(),
        bottom = pageInfo.heightPx.toFloat(),
      )
    }
  }
}

/**
 * Tile render request for a region of a page.
 *
 * Example:
 *
 * ```kotlin
 * val request = PdfPageTileRequest(
 *   pageIndex = 0,
 *   sourceRect = PdfPageRect.fullPage(pageInfo),
 *   outputWidthPx = pageInfo.widthPx * 2,
 *   outputHeightPx = pageInfo.heightPx * 2,
 * )
 * ```
 *
 * @param pageIndex Zero-based page index.
 * @param sourceRect Region of the page to render.
 * @param outputWidthPx Output bitmap width in pixels.
 * @param outputHeightPx Output bitmap height in pixels.
 */
data class PdfPageTileRequest(
  val pageIndex: Int,
  val sourceRect: PdfPageRect,
  val outputWidthPx: Int,
  val outputHeightPx: Int,
) {
  fun isValid(): Boolean {
    return sourceRect.isValid() && outputWidthPx > 0 && outputHeightPx > 0
  }
}

/**
 * Stable key for tile caches.
 *
 * @param documentIdentifier Document identifier from the source/session.
 * @param pageIndex Zero-based page index.
 * @param sourceRect Rendered page region.
 * @param outputWidthPx Output bitmap width.
 * @param outputHeightPx Output bitmap height.
 */
data class PdfTileKey(
  val documentIdentifier: String,
  val pageIndex: Int,
  val sourceRect: PdfPageRect,
  val outputWidthPx: Int,
  val outputHeightPx: Int,
)

/**
 * Helpers for building common tile requests.
 */
object PdfTileGrid {
  /**
   * Builds a full-page tile request.
   *
   * @param pageInfo Page metadata.
   * @param scale Integer output scale. Values below `1` are coerced to `1`.
   */
  fun fullPageRequest(
    pageInfo: PdfPageInfo,
    scale: Int,
  ): PdfPageTileRequest {
    val safeScale = scale.coerceAtLeast(1)
    return PdfPageTileRequest(
      pageIndex = pageInfo.pageIndex,
      sourceRect = PdfPageRect.fullPage(pageInfo),
      outputWidthPx = pageInfo.widthPx * safeScale,
      outputHeightPx = pageInfo.heightPx * safeScale,
    )
  }

  /**
   * Splits a page into fixed-size render tiles.
   *
   * Example:
   *
   * ```kotlin
   * val tiles = PdfTileGrid.fixedSizeTiles(pageInfo, tileSizePx = 512, renderScale = 2f)
   * ```
   *
   * @param pageInfo Page metadata.
   * @param tileSizePx Preferred output tile size.
   * @param renderScale Conversion factor from page units to output pixels.
   */
  fun fixedSizeTiles(
    pageInfo: PdfPageInfo,
    tileSizePx: Int,
    renderScale: Float,
  ): List<PdfPageTileRequest> {
    val safeTileSizePx = tileSizePx.coerceAtLeast(1)
    val safeRenderScale = renderScale.coerceAtLeast(0.1f)
    val tileWidthPageUnits = safeTileSizePx / safeRenderScale
    val tileHeightPageUnits = safeTileSizePx / safeRenderScale
    val requests = mutableListOf<PdfPageTileRequest>()

    var top = 0f
    while (top < pageInfo.heightPx) {
      var left = 0f
      val bottom = (top + tileHeightPageUnits).coerceAtMost(pageInfo.heightPx.toFloat())

      while (left < pageInfo.widthPx) {
        val right = (left + tileWidthPageUnits).coerceAtMost(pageInfo.widthPx.toFloat())
        val rect = PdfPageRect(left, top, right, bottom)

        requests += PdfPageTileRequest(
          pageIndex = pageInfo.pageIndex,
          sourceRect = rect,
          outputWidthPx = (rect.width * safeRenderScale).toInt().coerceAtLeast(1),
          outputHeightPx = (rect.height * safeRenderScale).toInt().coerceAtLeast(1),
        )

        left += tileWidthPageUnits
      }

      top += tileHeightPageUnits
    }

    return requests
  }
}

/**
 * Result of a render operation.
 *
 * @param PageImage Platform image type, such as Android `Bitmap`.
 */
sealed interface PdfRenderResult<out PageImage> {
  data class Success<PageImage>(
    val image: PageImage,
    val pageInfo: PdfPageInfo,
  ) : PdfRenderResult<PageImage>

  data class Failure(
    val error: MaterializeError,
  ) : PdfRenderResult<Nothing>
}

/**
 * Result of opening a document.
 *
 * @param PageImage Platform image type produced by the opened session.
 */
sealed interface PdfOpenResult<out PageImage> {
  data class Success<PageImage>(
    val document: PdfDocumentSession<PageImage>,
  ) : PdfOpenResult<PageImage>

  data class Failure(
    val error: MaterializeError,
  ) : PdfOpenResult<Nothing>
}

/**
 * Platform PDF document session.
 *
 * Implementations own platform renderer resources. Always call [close] when the session is no longer
 * needed. UI integrations should close sessions from lifecycle disposal.
 *
 * Example:
 *
 * ```kotlin
 * when (val opened = interactor.open(source)) {
 *   is PdfOpenResult.Success -> {
 *     val session = opened.document
 *     try {
 *       val page = session.pageInfo(0)
 *       val render = session.renderPage(PdfPageRenderRequest(0, scale = 2))
 *     } finally {
 *       session.close()
 *     }
 *   }
 *   is PdfOpenResult.Failure -> showError(opened.error)
 * }
 * ```
 *
 * @param PageImage Platform image type returned by render calls.
 */
interface PdfDocumentSession<PageImage> {
  val identifier: String
  val pageCount: Int
  val isClosed: Boolean

  /**
   * Returns page metadata for [pageIndex], or `null` if the page is unavailable.
   */
  fun pageInfo(pageIndex: Int): PdfPageInfo?

  /**
   * Renders an entire page.
   */
  suspend fun renderPage(request: PdfPageRenderRequest): PdfRenderResult<PageImage>

  /**
   * Renders a page region.
   */
  suspend fun renderTile(request: PdfPageTileRequest): PdfRenderResult<PageImage>

  /**
   * Releases platform renderer resources. Implementations should make repeated calls safe.
   * After this returns, [isClosed] should be `true`.
   */
  fun close()
}

/**
 * Opens platform PDF sessions from a platform-specific [Source].
 *
 * @param Source Platform source type, such as Android `PdfProvider`.
 * @param PageImage Platform image type returned by sessions opened by this interactor.
 */
interface PdfDocumentInteractor<Source, PageImage> {
  suspend fun open(source: Source): PdfOpenResult<PageImage>
}
