package arcanegolem.materialize.sample.kmp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.ImageBitmap
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.MaterializeErrorPolicy
import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.core.PdfPageRect
import arcanegolem.materialize.core.PdfPageTileRequest
import arcanegolem.materialize.core.PdfTileGrid
import kotlin.math.roundToInt

data class PdfDemoError(
  val code: String,
  val message: String,
  val retryable: Boolean,
)

data class PdfDemoState(
  val status: String = "Open the bundled sample PDF to start.",
  val isBusy: Boolean = false,
  val isOpen: Boolean = false,
  val documentIdentifier: String? = null,
  val pageCount: Int = 0,
  val pageIndex: Int = 0,
  val pageInfo: PdfPageInfo? = null,
  val renderScale: Int = 2,
  val tileSizePx: Int = 512,
  val tileRenderScale: Float = 2f,
  val sourceLeftFraction: Float = 0.25f,
  val sourceTopFraction: Float = 0.25f,
  val sourceWidthFraction: Float = 0.5f,
  val sourceHeightFraction: Float = 0.5f,
  val outputWidthPx: Int = 768,
  val outputHeightPx: Int = 768,
  val tileCount: Int = 0,
  val lastRequest: String = "No render request yet.",
  val lastImage: ImageBitmap? = null,
  val lastImageSize: String = "",
  val error: PdfDemoError? = null,
)

interface PdfDemoController {
  val state: State<PdfDemoState>

  fun openSample()
  fun closeDocument()
  fun refreshPageInfo()
  fun previousPage()
  fun nextPage()
  fun setRenderScale(scale: Int)
  fun setTileSize(sizePx: Int)
  fun setTileRenderScale(scale: Float)
  fun setSourceLeftFraction(value: Float)
  fun setSourceTopFraction(value: Float)
  fun setSourceWidthFraction(value: Float)
  fun setSourceHeightFraction(value: Float)
  fun renderFullPage()
  fun renderTile()
  fun generateTileGrid()
  fun renderFirstGridTile()
  fun renderOutOfRangePage()
  fun clearError()
}

@Composable
expect fun rememberPdfDemoController(): PdfDemoController

internal fun PdfDemoState.buildTileRequest(): PdfPageTileRequest? {
  val info = pageInfo ?: return null
  val sourceWidth = (info.widthPx * sourceWidthFraction.coerceIn(0.05f, 1f))
  val sourceHeight = (info.heightPx * sourceHeightFraction.coerceIn(0.05f, 1f))
  val maxLeft = (info.widthPx - sourceWidth).coerceAtLeast(0f)
  val maxTop = (info.heightPx - sourceHeight).coerceAtLeast(0f)
  val left = maxLeft * sourceLeftFraction.coerceIn(0f, 1f)
  val top = maxTop * sourceTopFraction.coerceIn(0f, 1f)

  return PdfPageTileRequest(
    pageIndex = pageIndex,
    sourceRect = PdfPageRect(
      left = left,
      top = top,
      right = left + sourceWidth,
      bottom = top + sourceHeight,
    ),
    outputWidthPx = outputWidthPx.coerceAtLeast(1),
    outputHeightPx = outputHeightPx.coerceAtLeast(1),
  )
}

internal fun PdfDemoState.buildTileGridRequests(): List<PdfPageTileRequest> {
  val info = pageInfo ?: return emptyList()
  return PdfTileGrid.fixedSizeTiles(
    pageInfo = info,
    tileSizePx = tileSizePx,
    renderScale = tileRenderScale,
  )
}

internal fun PdfPageTileRequest.describe(): String {
  return "renderTile(page=$pageIndex, rect=${sourceRect.describe()}, output=${outputWidthPx}x$outputHeightPx)"
}

internal fun PdfPageRect.describe(): String {
  return "(${left.round()} ${top.round()} ${right.round()} ${bottom.round()})"
}

internal fun MaterializeError.toDemoError(): PdfDemoError {
  return PdfDemoError(
    code = MaterializeErrorPolicy.diagnosticCode(this),
    message = message,
    retryable = MaterializeErrorPolicy.isRetryable(this),
  )
}

private fun Float.round(): String = (this * 10f).roundToInt().let { (it / 10f).toString() }
