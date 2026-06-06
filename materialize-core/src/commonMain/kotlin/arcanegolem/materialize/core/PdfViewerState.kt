package arcanegolem.materialize.core

/**
 * Shared high-level viewer state for custom UI state machines.
 *
 * This type is intentionally image-agnostic. Platform renderers can use it to expose loading,
 * loaded, rendering, and failed states to Android, iOS, or common Compose UI.
 */
sealed interface PdfViewerState {
  /**
   * No document has been requested yet.
   */
  data object Idle : PdfViewerState

  /**
   * A document is opening or downloading.
   *
   * @param progress Optional progress fraction in `0f..1f` when a source can report it.
   */
  data class Loading(
    val progress: Float? = null,
  ) : PdfViewerState

  /**
   * A document is open and ready for interaction.
   *
   * @param pageCount Total page count.
   * @param currentPage Zero-based current page.
   */
  data class Loaded(
    val pageCount: Int,
    val currentPage: Int,
  ) : PdfViewerState

  /**
   * A page render is in progress.
   *
   * @param page Zero-based page being rendered.
   * @param pageCount Total page count.
   */
  data class Rendering(
    val page: Int,
    val pageCount: Int,
  ) : PdfViewerState

  /**
   * Opening or rendering failed.
   *
   * @param error Typed failure.
   * @param canRetry Whether the current operation can be retried without extra user action.
   */
  data class Failed(
    val error: MaterializeError,
    val canRetry: Boolean,
  ) : PdfViewerState
}
