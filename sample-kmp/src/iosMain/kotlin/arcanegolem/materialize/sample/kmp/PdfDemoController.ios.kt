package arcanegolem.materialize.sample.kmp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import arcanegolem.materialize.core.MaterializeError

@Composable
actual fun rememberPdfDemoController(): PdfDemoController {
  return remember {
    IosPdfDemoController()
  }
}

private class IosPdfDemoController : PdfDemoController {
  private val mutableState = mutableStateOf(
    PdfDemoState(
      status = "The shared iOS viewer is PDFKit-backed through MaterializePdfViewer. Programmatic iOS rendering is exposed by native Swift MaterializeKit.",
      error = MaterializeError.UnsupportedDocument(
        "The API lab uses Android Bitmap rendering; use the native Swift MaterializeKit demo for iOS page and tile rendering"
      ).toDemoError(),
    )
  )

  override val state: State<PdfDemoState> = mutableState

  override fun openSample() = unsupported()
  override fun closeDocument() = unsupported()
  override fun refreshPageInfo() = unsupported()
  override fun previousPage() = unsupported()
  override fun nextPage() = unsupported()
  override fun setRenderScale(scale: Int) = update { it.copy(renderScale = scale.coerceIn(1, 4)) }
  override fun setTileSize(sizePx: Int) = update { it.copy(tileSizePx = sizePx.coerceIn(128, 1024)) }
  override fun setTileRenderScale(scale: Float) = update { it.copy(tileRenderScale = scale.coerceIn(0.5f, 4f)) }
  override fun setSourceLeftFraction(value: Float) = update { it.copy(sourceLeftFraction = value.coerceIn(0f, 1f)) }
  override fun setSourceTopFraction(value: Float) = update { it.copy(sourceTopFraction = value.coerceIn(0f, 1f)) }
  override fun setSourceWidthFraction(value: Float) = update { it.copy(sourceWidthFraction = value.coerceIn(0.05f, 1f)) }
  override fun setSourceHeightFraction(value: Float) = update { it.copy(sourceHeightFraction = value.coerceIn(0.05f, 1f)) }
  override fun renderFullPage() = unsupported()
  override fun renderTile() = unsupported()
  override fun generateTileGrid() = unsupported()
  override fun renderFirstGridTile() = unsupported()
  override fun renderOutOfRangePage() = unsupported()
  override fun clearError() = update { it.copy(error = null) }

  private fun unsupported() {
    update {
      it.copy(
        status = "Use the native Swift MaterializeKit sample for PDFKit rendering on iOS.",
        error = MaterializeError.UnsupportedDocument(
          "Common Compose iOS viewing is available; programmatic page and tile rendering is exposed by native Swift APIs"
        ).toDemoError(),
      )
    }
  }

  private fun update(transform: (PdfDemoState) -> PdfDemoState) {
    mutableState.value = transform(mutableState.value)
  }
}
