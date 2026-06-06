package arcanegolem.materialize.viewer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

internal val PdfPageColorMode.viewerBackgroundColor: Color
  get() = when (this) {
    PdfPageColorMode.Normal -> Color(0xFFF7F8FA)
    PdfPageColorMode.Night -> Color(0xFF0F172A)
  }

internal val PdfPageColorMode.pageBackgroundColor: Color
  get() = when (this) {
    PdfPageColorMode.Normal -> Color.White
    PdfPageColorMode.Night -> Color(0xFF020617)
  }

internal fun PdfPageColorMode.pageColorFilter(): ColorFilter? =
  when (this) {
    PdfPageColorMode.Normal -> null
    PdfPageColorMode.Night -> ColorFilter.colorMatrix(
      ColorMatrix(
        floatArrayOf(
          -1f, 0f, 0f, 0f, 255f,
          0f, -1f, 0f, 0f, 255f,
          0f, 0f, -1f, 0f, 255f,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    )
  }
