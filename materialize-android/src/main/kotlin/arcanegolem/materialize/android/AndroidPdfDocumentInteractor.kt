package arcanegolem.materialize.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfDocumentInteractor
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.core.PdfPageRect
import arcanegolem.materialize.core.PdfPageRenderRequest
import arcanegolem.materialize.core.PdfPageTileRequest
import arcanegolem.materialize.core.PdfRenderResult
import arcanegolem.materialize.core.PdfTileGrid
import arcanegolem.materialize.providers.PdfProvider
import arcanegolem.materialize.providers.PdfProviderOpenResult
import arcanegolem.materialize.providers.PdfProviderResolver
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AndroidPdfDocumentInteractor(
  context: Context,
  cacheOptions: PdfCacheOptions? = null,
) : PdfDocumentInteractor<PdfProvider, Bitmap> {
  private val resolver = if (cacheOptions == null) {
    PdfProviderResolver(context.applicationContext)
  } else {
    PdfProviderResolver(context.applicationContext, cacheOptions)
  }

  override suspend fun open(source: PdfProvider): PdfOpenResult<Bitmap> {
    return when (val openResult = resolver.open(source)) {
      is PdfProviderOpenResult.Failure -> PdfOpenResult.Failure(openResult.error)
      is PdfProviderOpenResult.Success -> {
        try {
          val renderer = PdfRenderer(openResult.parcelFileDescriptor)
          PdfOpenResult.Success(
            AndroidPdfDocumentSession(
              identifier = source.identifier,
              renderer = renderer,
              closeParcelFileDescriptor = {
                try {
                  openResult.parcelFileDescriptor.close()
                } finally {
                  openResult.cleanup()
                }
              },
            )
          )
        } catch (e: SecurityException) {
          openResult.parcelFileDescriptor.closeQuietly()
          openResult.cleanup()
          PdfOpenResult.Failure(
            MaterializeError.PermissionDenied(
              message = "Permission denied while opening PDF renderer",
              cause = e,
            )
          )
        } catch (e: Throwable) {
          openResult.parcelFileDescriptor.closeQuietly()
          openResult.cleanup()
          PdfOpenResult.Failure(
            MaterializeError.UnsupportedDocument(
              message = "Unable to open PDF document",
              cause = e,
            )
          )
        }
      }
    }
  }
}

class AndroidPdfDocumentSession(
  override val identifier: String,
  private val renderer: PdfRenderer,
  private val closeParcelFileDescriptor: () -> Unit,
) : PdfDocumentSession<Bitmap> {
  private val mutex = Mutex()
  private val rendererLock = Any()
  private val knownPageCount = renderer.pageCount

  @Volatile
  private var closed = false

  override val isClosed: Boolean
    get() = synchronized(rendererLock) { closed }

  override val pageCount: Int
    get() = synchronized(rendererLock) {
      if (closed) knownPageCount else renderer.pageCount
    }

  override fun pageInfo(pageIndex: Int): PdfPageInfo? {
    return synchronized(rendererLock) {
      if (closed || pageIndex !in 0 until knownPageCount) return@synchronized null

      try {
        renderer.openPage(pageIndex).use { page ->
          PdfPageInfo(
            pageIndex = pageIndex,
            widthPx = page.width,
            heightPx = page.height,
          )
        }
      } catch (_: Throwable) {
        null
      }
    }
  }

  override suspend fun renderPage(request: PdfPageRenderRequest): PdfRenderResult<Bitmap> {
    if (isClosed) return PdfRenderResult.Failure(closedError())

    val safePageCount = pageCount
    if (request.pageIndex !in 0 until safePageCount) {
      return PdfRenderResult.Failure(
        MaterializeError.PageOutOfRange(
          requestedPageIndex = request.pageIndex,
          pageCount = safePageCount,
        )
      )
    }

    val info = pageInfo(request.pageIndex) ?: return PdfRenderResult.Failure(
      if (isClosed) {
        closedError()
      } else {
        MaterializeError.RenderFailed(
          pageIndex = request.pageIndex,
          message = "Unable to read PDF page metadata",
        )
      }
    )

    return renderTile(PdfTileGrid.fullPageRequest(info, request.scale))
  }

  override suspend fun renderTile(request: PdfPageTileRequest): PdfRenderResult<Bitmap> {
    if (isClosed) return PdfRenderResult.Failure(closedError())

    val safePageCount = pageCount
    if (request.pageIndex !in 0 until safePageCount) {
      return PdfRenderResult.Failure(
        MaterializeError.PageOutOfRange(
          requestedPageIndex = request.pageIndex,
          pageCount = safePageCount,
        )
      )
    }

    if (!request.isValid()) {
      return PdfRenderResult.Failure(
        MaterializeError.RenderFailed(
          pageIndex = request.pageIndex,
          message = "Invalid PDF tile render request",
        )
      )
    }

    return mutex.withLock {
      synchronized(rendererLock) {
        if (closed) return@withLock PdfRenderResult.Failure(closedError())

        try {
          renderer.openPage(request.pageIndex).use { page ->
            val pageInfo = PdfPageInfo(
              pageIndex = request.pageIndex,
              widthPx = page.width,
              heightPx = page.height,
            )
            val sourceRect = request.sourceRect.clampTo(pageInfo)

            if (!sourceRect.isValid()) {
              return@withLock PdfRenderResult.Failure(
                MaterializeError.RenderFailed(
                  pageIndex = request.pageIndex,
                  message = "PDF tile source rectangle is outside the page",
                )
              )
            }

            val bitmap = Bitmap.createBitmap(
              request.outputWidthPx,
              request.outputHeightPx,
              Bitmap.Config.ARGB_8888
            )

            Canvas(bitmap).drawColor(Color.WHITE)
            val matrix = sourceRect.toRenderMatrix(
              outputWidthPx = request.outputWidthPx,
              outputHeightPx = request.outputHeightPx,
            )
            page.render(
              bitmap,
              Rect(0, 0, request.outputWidthPx, request.outputHeightPx),
              matrix,
              PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
            )

            PdfRenderResult.Success(
              image = bitmap,
              pageInfo = PdfPageInfo(
                pageIndex = request.pageIndex,
                widthPx = bitmap.width,
                heightPx = bitmap.height,
              ),
            )
          }
        } catch (e: Throwable) {
          PdfRenderResult.Failure(
            MaterializeError.RenderFailed(
              pageIndex = request.pageIndex,
              message = "Unable to render PDF page",
              cause = e,
            )
          )
        }
      }
    }
  }

  override fun close() {
    synchronized(rendererLock) {
      if (closed) return

      closed = true
      try {
        renderer.close()
      } finally {
        closeParcelFileDescriptor()
      }
    }
  }

  private fun closedError(): MaterializeError {
    return MaterializeError.SourceUnavailable(
      message = "PDF document session is closed",
    )
  }
}

private fun android.os.ParcelFileDescriptor.closeQuietly() {
  try {
    close()
  } catch (_: Throwable) {
  }
}

private fun PdfPageRect.toRenderMatrix(
  outputWidthPx: Int,
  outputHeightPx: Int,
): Matrix {
  return Matrix().apply {
    setRectToRect(
      RectF(left, top, right, bottom),
      RectF(0f, 0f, outputWidthPx.toFloat(), outputHeightPx.toFloat()),
      Matrix.ScaleToFit.FILL,
    )
  }
}
