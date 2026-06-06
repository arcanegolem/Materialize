package arcanegolem.materialize.core

/**
 * Small shared controller helpers for page navigation UI.
 *
 * UI page inputs are usually one-based (`1` means the first page), while renderer APIs use
 * zero-based indexes. This helper centralizes that conversion and clamping.
 */
class PdfViewerController {
  /**
   * Parses one-based user input into a zero-based page index.
   *
   * Returns `null` when [input] is not an integer. Values outside the document range are clamped.
   */
  fun parsePageInput(input: String, pageCount: Int): Int? {
    val requestedPage = input.trim().toIntOrNull() ?: return null
    return clampPageIndex(requestedPage - 1, pageCount)
  }

  /**
   * Clamps a zero-based [pageIndex] into the valid range for [pageCount].
   */
  fun clampPageIndex(pageIndex: Int, pageCount: Int): Int {
    if (pageCount <= 0) return 0
    return pageIndex.coerceIn(0, pageCount - 1)
  }
}
