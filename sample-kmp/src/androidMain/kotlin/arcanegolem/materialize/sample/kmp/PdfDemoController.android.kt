package arcanegolem.materialize.sample.kmp

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import arcanegolem.materialize.android.AndroidPdfDocumentInteractor
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.core.PdfPageRenderRequest
import arcanegolem.materialize.core.PdfPageTileRequest
import arcanegolem.materialize.core.PdfRenderResult
import arcanegolem.materialize.providers.PdfProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

@Composable
actual fun rememberPdfDemoController(): PdfDemoController {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  val controller = remember(context, scope) {
    AndroidPdfDemoController(context, scope)
  }

  DisposableEffect(controller) {
    onDispose {
      controller.closeDocument()
    }
  }

  return controller
}

private class AndroidPdfDemoController(
  private val context: Context,
  private val scope: CoroutineScope,
) : PdfDemoController {
  private val interactor = AndroidPdfDocumentInteractor(context)
  private val mutableState = mutableStateOf(PdfDemoState())
  private var session: PdfDocumentSession<Bitmap>? = null

  override val state: State<PdfDemoState> = mutableState

  override fun openSample() {
    launchBusy("Opening sample PDF...") {
      session?.close()
      session = null

      val source = PdfProvider.ResProvider(
        resId = samplePdfResourceId(),
        bitmapScale = 1,
        identifier = "sample_multipage",
      )

      when (val result = interactor.open(source)) {
        is PdfOpenResult.Failure -> {
          update {
            it.copy(
              isOpen = false,
              documentIdentifier = null,
              pageCount = 0,
              pageInfo = null,
              status = "Unable to open sample PDF.",
              error = result.error.toDemoError(),
            )
          }
        }
        is PdfOpenResult.Success -> {
          session = result.document
          val pageInfo = result.document.pageInfo(0)
          update {
            it.copy(
              isOpen = true,
              documentIdentifier = result.document.identifier,
              pageCount = result.document.pageCount,
              pageIndex = 0,
              pageInfo = pageInfo,
              tileCount = 0,
              status = "Opened ${result.document.identifier}.",
              lastRequest = "open(PdfProvider.ResProvider(...))",
              error = null,
            )
          }
        }
      }
    }
  }

  override fun closeDocument() {
    session?.close()
    session = null
    update {
      PdfDemoState(
        status = if (it.isOpen) "Closed ${it.documentIdentifier}." else it.status,
      )
    }
  }

  override fun refreshPageInfo() {
    val document = requireOpenDocument() ?: return
    val pageInfo = document.pageInfo(mutableState.value.pageIndex)
    if (pageInfo == null) {
      setError(
        MaterializeError.PageOutOfRange(
          requestedPageIndex = mutableState.value.pageIndex,
          pageCount = document.pageCount,
        )
      )
      return
    }

    update {
      it.copy(
        pageInfo = pageInfo,
        status = "Loaded pageInfo(${it.pageIndex}).",
        lastRequest = "pageInfo(${it.pageIndex})",
        error = null,
      )
    }
  }

  override fun previousPage() {
    setPageIndex((mutableState.value.pageIndex - 1).coerceAtLeast(0))
  }

  override fun nextPage() {
    val maxPage = (mutableState.value.pageCount - 1).coerceAtLeast(0)
    setPageIndex((mutableState.value.pageIndex + 1).coerceAtMost(maxPage))
  }

  override fun setRenderScale(scale: Int) {
    update { it.copy(renderScale = scale.coerceIn(1, 4)) }
  }

  override fun setTileSize(sizePx: Int) {
    val snapped = ((sizePx.coerceIn(128, 1024) + 63) / 128) * 128
    update { it.copy(tileSizePx = snapped.coerceIn(128, 1024)) }
  }

  override fun setTileRenderScale(scale: Float) {
    update { it.copy(tileRenderScale = scale.coerceIn(0.5f, 4f)) }
  }

  override fun setSourceLeftFraction(value: Float) {
    update { it.copy(sourceLeftFraction = value.coerceIn(0f, 1f)) }
  }

  override fun setSourceTopFraction(value: Float) {
    update { it.copy(sourceTopFraction = value.coerceIn(0f, 1f)) }
  }

  override fun setSourceWidthFraction(value: Float) {
    update { it.copy(sourceWidthFraction = value.coerceIn(0.05f, 1f)) }
  }

  override fun setSourceHeightFraction(value: Float) {
    update { it.copy(sourceHeightFraction = value.coerceIn(0.05f, 1f)) }
  }

  override fun renderFullPage() {
    val document = requireOpenDocument() ?: return
    val current = mutableState.value
    val request = PdfPageRenderRequest(
      pageIndex = current.pageIndex,
      scale = current.renderScale,
    )

    launchBusy("Rendering full page...") {
      when (val result = document.renderPage(request)) {
        is PdfRenderResult.Failure -> setError(result.error)
        is PdfRenderResult.Success -> setImageResult(
          result = result,
          status = "Rendered full page at ${request.scale}x.",
          request = "renderPage(page=${request.pageIndex}, scale=${request.scale})",
        )
      }
    }
  }

  override fun renderTile() {
    val document = requireOpenDocument() ?: return
    val request = mutableState.value.buildTileRequest()
    if (request == null) {
      setError(MaterializeError.SourceUnavailable("Page info is required before tile rendering"))
      return
    }

    renderTileRequest(document, request, "Rendered custom tile.")
  }

  override fun generateTileGrid() {
    val requests = mutableState.value.buildTileGridRequests()
    if (requests.isEmpty()) {
      setError(MaterializeError.SourceUnavailable("Page info is required before generating tiles"))
      return
    }

    update {
      it.copy(
        tileCount = requests.size,
        status = "Generated ${requests.size} fixed-size tile requests.",
        lastRequest = "PdfTileGrid.fixedSizeTiles(page=${it.pageIndex}, tileSize=${it.tileSizePx}, scale=${it.tileRenderScale})",
        error = null,
      )
    }
  }

  override fun renderFirstGridTile() {
    val document = requireOpenDocument() ?: return
    val request = mutableState.value.buildTileGridRequests().firstOrNull()
    if (request == null) {
      setError(MaterializeError.SourceUnavailable("Page info is required before rendering a grid tile"))
      return
    }

    renderTileRequest(document, request, "Rendered first generated tile.")
  }

  override fun renderOutOfRangePage() {
    val document = requireOpenDocument() ?: return
    val request = PdfPageRenderRequest(
      pageIndex = document.pageCount + 1,
      scale = mutableState.value.renderScale,
    )

    launchBusy("Rendering invalid page request...") {
      when (val result = document.renderPage(request)) {
        is PdfRenderResult.Failure -> setError(result.error, "Received expected page range error.")
        is PdfRenderResult.Success -> setImageResult(
          result = result,
          status = "Unexpectedly rendered out-of-range page.",
          request = "renderPage(page=${request.pageIndex}, scale=${request.scale})",
        )
      }
    }
  }

  override fun clearError() {
    update { it.copy(error = null) }
  }

  private fun setPageIndex(pageIndex: Int) {
    val document = requireOpenDocument() ?: return
    val pageInfo = document.pageInfo(pageIndex)
    if (pageInfo == null) {
      setError(MaterializeError.PageOutOfRange(pageIndex, document.pageCount))
      return
    }

    update {
      it.copy(
        pageIndex = pageIndex,
        pageInfo = pageInfo,
        status = "Selected page ${pageIndex + 1}.",
        lastRequest = "pageInfo($pageIndex)",
        error = null,
      )
    }
  }

  private fun renderTileRequest(
    document: PdfDocumentSession<Bitmap>,
    request: PdfPageTileRequest,
    status: String,
  ) {
    launchBusy("Rendering tile...") {
      when (val result = document.renderTile(request)) {
        is PdfRenderResult.Failure -> setError(result.error)
        is PdfRenderResult.Success -> setImageResult(
          result = result,
          status = status,
          request = request.describe(),
        )
      }
    }
  }

  private fun setImageResult(
    result: PdfRenderResult.Success<Bitmap>,
    status: String,
    request: String,
  ) {
    val bitmap = result.image
    update {
      it.copy(
        status = status,
        lastRequest = request,
        lastImage = bitmap.asImageBitmap(),
        lastImageSize = "${bitmap.width}x${bitmap.height}px",
        pageInfo = result.pageInfo,
        error = null,
      )
    }
  }

  private fun requireOpenDocument(): PdfDocumentSession<Bitmap>? {
    val document = session
    if (document == null) {
      setError(MaterializeError.SourceUnavailable("Open a PDF document before calling document APIs"))
      return null
    }
    return document
  }

  private fun launchBusy(
    busyStatus: String,
    block: suspend () -> Unit,
  ) {
    scope.launch {
      update { it.copy(isBusy = true, status = busyStatus, error = null) }
      try {
        block()
      } catch (e: CancellationException) {
        update { it.copy(error = MaterializeError.Cancelled(cause = e).toDemoError()) }
        throw e
      } catch (e: Throwable) {
        setError(MaterializeError.Unknown("Unexpected sample app failure", e))
      } finally {
        update { it.copy(isBusy = false) }
      }
    }
  }

  private fun setError(
    error: MaterializeError,
    status: String = "Document API call failed.",
  ) {
    update {
      it.copy(
        status = status,
        error = error.toDemoError(),
        lastRequest = it.lastRequest,
      )
    }
  }

  private fun update(transform: (PdfDemoState) -> PdfDemoState) {
    mutableState.value = transform(mutableState.value)
  }

  private fun samplePdfResourceId(): Int {
    val resId = context.resources.getIdentifier(
      "sample_multipage",
      "raw",
      "arcanegolem.materialize.sample.android",
    )
    if (resId == 0) {
      throw IllegalStateException("sample_multipage raw resource was not found in the Android sample app")
    }
    return resId
  }
}
