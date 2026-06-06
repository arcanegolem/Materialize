@file:OptIn(arcanegolem.materialize.core.MaterializeExperimentalApi::class)

package arcanegolem.materialize.viewer

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.core.PdfPageRenderRequest
import arcanegolem.materialize.core.PdfRenderResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Page-by-page horizontal pager PDF viewer for Android-backed document sessions.
 *
 * This primitive does not open documents. Provide an already-open [PdfDocumentSession], usually
 * from `AndroidPdfDocumentInteractor.open(...)`. The viewer renders the current page and neighbor
 * pages as full-page bitmaps, stores them in a bounded pixel cache, and supports pinch zoom plus
 * panning while zoomed.
 *
 * @param document Open Android PDF document session.
 * @param modifier Modifier applied to the viewer root.
 * @param config Render, cache, zoom, and prefetch configuration.
 * @param statusContent Optional status/control slot.
 * @param loadingContent Content shown while page metadata is loading.
 * @param pageLoadingContent Content shown before an individual page bitmap is available.
 */
@Composable
fun PdfHorizontalPagerViewer(
  document: PdfDocumentSession<Bitmap>,
  modifier: Modifier = Modifier,
  config: PdfPagerViewerConfig = PdfPagerViewerConfig(),
  statusContent: @Composable (
    metrics: PdfPagerViewerMetrics,
    error: MaterializeError?,
    reset: () -> Unit,
  ) -> Unit = { metrics, error, reset ->
    DefaultPdfPagerViewerStatus(
      title = "Horizontal PDF pager",
      metrics = metrics,
      error = error,
      reset = reset,
    )
  },
  loadingContent: @Composable () -> Unit = {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
  },
  pageLoadingContent: @Composable () -> Unit = {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(strokeWidth = 2.dp)
    }
  },
) {
  PdfPagerViewer(
    document = document,
    modifier = modifier.testTag("pdf-horizontal-pager-viewer"),
    config = config,
    orientation = PdfPagerOrientation.Horizontal,
    statusContent = statusContent,
    loadingContent = loadingContent,
    pageLoadingContent = pageLoadingContent,
  )
}

/**
 * Page-by-page vertical pager PDF viewer for Android-backed document sessions.
 *
 * This is the vertical counterpart of [PdfHorizontalPagerViewer]. It uses the same headless
 * document session, render cache, and pinch-to-zoom behavior, but pages vertically.
 */
@Composable
fun PdfVerticalPagerViewer(
  document: PdfDocumentSession<Bitmap>,
  modifier: Modifier = Modifier,
  config: PdfPagerViewerConfig = PdfPagerViewerConfig(),
  statusContent: @Composable (
    metrics: PdfPagerViewerMetrics,
    error: MaterializeError?,
    reset: () -> Unit,
  ) -> Unit = { metrics, error, reset ->
    DefaultPdfPagerViewerStatus(
      title = "Vertical PDF pager",
      metrics = metrics,
      error = error,
      reset = reset,
    )
  },
  loadingContent: @Composable () -> Unit = {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
  },
  pageLoadingContent: @Composable () -> Unit = {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(strokeWidth = 2.dp)
    }
  },
) {
  PdfPagerViewer(
    document = document,
    modifier = modifier.testTag("pdf-vertical-pager-viewer"),
    config = config,
    orientation = PdfPagerOrientation.Vertical,
    statusContent = statusContent,
    loadingContent = loadingContent,
    pageLoadingContent = pageLoadingContent,
  )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PdfPagerViewer(
  document: PdfDocumentSession<Bitmap>,
  modifier: Modifier,
  config: PdfPagerViewerConfig,
  orientation: PdfPagerOrientation,
  statusContent: @Composable (
    metrics: PdfPagerViewerMetrics,
    error: MaterializeError?,
    reset: () -> Unit,
  ) -> Unit,
  loadingContent: @Composable () -> Unit,
  pageLoadingContent: @Composable () -> Unit,
) {
  val coroutineScope = rememberCoroutineScope()
  val pageCache = remember(document.identifier, config.pageCacheMaxPixels) {
    PdfPixelBudgetCache<PdfRenderedPageKey>(maxPixels = config.pageCacheMaxPixels)
  }
  val renderedPages = remember(document.identifier) { mutableStateMapOf<PdfRenderedPageKey, ImageBitmap>() }
  var pageInfos by remember(document.identifier) { mutableStateOf<List<PdfPageInfo>>(emptyList()) }
  var error by remember(document.identifier) { mutableStateOf<MaterializeError?>(null) }
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  var zoom by remember(document.identifier) { mutableFloatStateOf(config.safeMinZoom) }
  var pan by remember(document.identifier) { mutableStateOf(Offset.Zero) }
  var isTransformGestureActive by remember { mutableStateOf(false) }
  val pagerState = rememberPagerState(pageCount = { pageInfos.size.coerceAtLeast(1) })

  val renderScale by remember(config, zoom) {
    derivedStateOf {
      pdfLazyViewerRenderScale(
        zoom = zoom,
        maxRenderScale = config.safeMaxRenderScale,
      )
    }
  }
  val pagesToRender by remember(config, pagerState.currentPage, pageInfos) {
    derivedStateOf {
      neighboringPdfPages(
        visiblePages = listOf(pagerState.currentPage),
        pageCount = pageInfos.size,
        neighborPageCount = config.safeNeighborPageCount,
      )
    }
  }

  LaunchedEffect(document.identifier) {
    renderedPages.clear()
    pageCache.clear {}

    val result = withContext(Dispatchers.IO) {
      runCatching {
        (0 until document.pageCount).mapNotNull { pageIndex ->
          document.pageInfo(pageIndex)
        }
      }
    }
    result
      .onSuccess { pageInfos = it }
      .onFailure { throwable -> error = throwable.toPdfPagerError() }
  }

  LaunchedEffect(document.identifier, pagerState.currentPage) {
    zoom = config.safeMinZoom
    pan = Offset.Zero
  }

  LaunchedEffect(document.identifier, pagesToRender, renderScale) {
    pagesToRender.forEach { pageIndex ->
      val key = PdfRenderedPageKey(pageIndex = pageIndex, renderScale = renderScale)
      if (pageCache.contains(key) && renderedPages.containsKey(key)) return@forEach

      when (val result = withContext(Dispatchers.IO) {
        document.renderPage(PdfPageRenderRequest(pageIndex = pageIndex, scale = renderScale))
      }) {
        is PdfRenderResult.Failure -> error = result.error
        is PdfRenderResult.Success -> {
          val bitmap = result.image
          renderedPages[key] = bitmap.asImageBitmap()
          pageCache.put(
            key = key,
            pixels = bitmap.width * bitmap.height,
            onEvict = { evictedKey -> renderedPages.remove(evictedKey) },
          )
          error = null
        }
      }
    }
  }

  val metrics = PdfPagerViewerMetrics(
    pageIndex = pagerState.currentPage.coerceAtMost((pageInfos.size - 1).coerceAtLeast(0)),
    pageCount = pageInfos.size,
    zoom = zoom,
    renderScale = renderScale,
    cachedPages = renderedPages.size,
  )

  Column(modifier = modifier.background(config.pageColorMode.viewerBackgroundColor)) {
    statusContent(metrics, error) {
      zoom = config.safeMinZoom
      pan = Offset.Zero
      coroutineScope.launch { pagerState.animateScrollToPage(0) }
    }

    if (pageInfos.isEmpty()) {
      loadingContent()
    } else {
      PdfPager(
        orientation = orientation,
        pagerState = pagerState,
        userScrollEnabled = zoom <= config.safeMinZoom && !isTransformGestureActive,
        modifier = Modifier
          .fillMaxSize()
          .clipToBounds()
          .onSizeChanged { viewportSize = it }
          .pointerInput(viewportSize, config) {
            detectPdfPagerTransformGestures(
              onTransformGestureActiveChanged = { active ->
                isTransformGestureActive = active
              },
            ) { gesture ->
              val nextZoom = (zoom * gesture.zoom).coerceIn(config.safeMinZoom, config.safeMaxZoom)
              val nextPan = if (nextZoom <= config.safeMinZoom) {
                Offset.Zero
              } else {
                calculatePdfPagerPan(
                  viewportSize = viewportSize,
                  centroid = gesture.centroid,
                  previousZoom = zoom,
                  nextZoom = nextZoom,
                  previousPan = pan,
                  gesturePan = gesture.pan,
                )
              }
              zoom = nextZoom
              pan = nextPan
            }
          },
      ) { pageIndex ->
        val pageInfo = pageInfos.getOrNull(pageIndex) ?: return@PdfPager
        val image = renderedPages[PdfRenderedPageKey(pageIndex, renderScale)]
          ?: renderedPages[PdfRenderedPageKey(pageIndex, 1)]
        PdfPagerPage(
          pageInfo = pageInfo,
          image = image,
          viewportSize = viewportSize,
          zoom = zoom,
          pan = pan,
          pageColorMode = config.pageColorMode,
          pageLoadingContent = pageLoadingContent,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PdfPager(
  orientation: PdfPagerOrientation,
  pagerState: PagerState,
  userScrollEnabled: Boolean,
  modifier: Modifier,
  pageContent: @Composable (pageIndex: Int) -> Unit,
) {
  when (orientation) {
    PdfPagerOrientation.Horizontal -> HorizontalPager(
      state = pagerState,
      userScrollEnabled = userScrollEnabled,
      modifier = modifier.testTag("pdf-horizontal-pager"),
    ) { pageIndex ->
      pageContent(pageIndex)
    }

    PdfPagerOrientation.Vertical -> VerticalPager(
      state = pagerState,
      userScrollEnabled = userScrollEnabled,
      modifier = modifier.testTag("pdf-vertical-pager"),
    ) { pageIndex ->
      pageContent(pageIndex)
    }
  }
}

@Composable
private fun PdfPagerPage(
  pageInfo: PdfPageInfo,
  image: ImageBitmap?,
  viewportSize: IntSize,
  zoom: Float,
  pan: Offset,
  pageColorMode: PdfPageColorMode,
  pageLoadingContent: @Composable () -> Unit,
) {
  val density = LocalDensity.current
  val viewportWidthPx = viewportSize.width.coerceAtLeast(1).toFloat()
  val viewportHeightPx = viewportSize.height.coerceAtLeast(1).toFloat()
  val fitScale = minOf(
    viewportWidthPx / pageInfo.widthPx,
    viewportHeightPx / pageInfo.heightPx,
  )
  val baseWidthPx = pageInfo.widthPx * fitScale
  val baseHeightPx = pageInfo.heightPx * fitScale
  val baseWidthDp = with(density) { baseWidthPx.toDp() }
  val baseHeightDp = with(density) { baseHeightPx.toDp() }

  Box(
    modifier = Modifier.fillMaxSize().padding(12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = pageColorMode.pageBackgroundColor,
      shape = RoundedCornerShape(4.dp),
      shadowElevation = 2.dp,
      modifier = Modifier
        .width(baseWidthDp)
        .height(baseHeightDp)
        .graphicsLayer(
          scaleX = zoom,
          scaleY = zoom,
          translationX = pan.x,
          translationY = pan.y,
          transformOrigin = TransformOrigin(0.5f, 0.5f),
        ),
    ) {
      if (image == null) {
        pageLoadingContent()
      } else {
        Image(
          bitmap = image,
          contentDescription = "PDF pager page ${pageInfo.pageIndex + 1}",
          contentScale = ContentScale.FillBounds,
          colorFilter = pageColorMode.pageColorFilter(),
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun DefaultPdfPagerViewerStatus(
  title: String,
  metrics: PdfPagerViewerMetrics,
  error: MaterializeError?,
  reset: () -> Unit,
) {
  Surface(color = Color.White, tonalElevation = 2.dp) {
    Column(Modifier.fillMaxWidth().padding(12.dp).testTag("pdf-pager-status")) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(title, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "page ${metrics.pageIndex + 1}/${metrics.pageCount.coerceAtLeast(1)} | zoom ${(metrics.zoom * 100f).roundToInt()}% | render ${metrics.renderScale}x | pages ${metrics.cachedPages}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF4B5563),
          )
        }
        Button(onClick = reset) {
          Text("Reset")
        }
      }
      error?.let {
        Spacer(Modifier.height(6.dp))
        Text(
          text = it.message,
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF9F1239),
        )
      }
    }
  }
}

private enum class PdfPagerOrientation {
  Horizontal,
  Vertical,
}

private data class PdfPagerTransform(
  val centroid: Offset,
  val pan: Offset,
  val zoom: Float,
)

private suspend fun PointerInputScope.detectPdfPagerTransformGestures(
  onTransformGestureActiveChanged: (Boolean) -> Unit,
  onGesture: (PdfPagerTransform) -> Unit,
) {
  awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false)
    var wasTransformGestureActive = false

    try {
      do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val activePointerCount = event.changes.count { it.pressed }
        val isTransformGestureActive = activePointerCount > 1

        if (isTransformGestureActive != wasTransformGestureActive) {
          wasTransformGestureActive = isTransformGestureActive
          onTransformGestureActiveChanged(isTransformGestureActive)
        }

        if (isTransformGestureActive) {
          val transform = event.changes.calculatePdfPagerPointerTransform()
          if (transform != null && (transform.pan != Offset.Zero || transform.zoom != 1f)) {
            onGesture(transform)
          }

          event.changes.forEach { change ->
            if (change.positionChanged()) {
              change.consume()
            }
          }
        }
      } while (event.changes.any { it.pressed })
    } finally {
      if (wasTransformGestureActive) {
        onTransformGestureActiveChanged(false)
      }
    }
  }
}

private fun List<androidx.compose.ui.input.pointer.PointerInputChange>.calculatePdfPagerPointerTransform(): PdfPagerTransform? {
  val changes = filter { change -> change.pressed && change.previousPressed }
  if (changes.size < 2) return null

  val currentCentroid = changes
    .fold(Offset.Zero) { accumulator, change -> accumulator + change.position } / changes.size.toFloat()
  val previousCentroid = changes
    .fold(Offset.Zero) { accumulator, change -> accumulator + change.previousPosition } / changes.size.toFloat()
  val currentDistance = changes
    .sumOf { change -> (change.position - currentCentroid).getDistance().toDouble() }
    .toFloat() / changes.size
  val previousDistance = changes
    .sumOf { change -> (change.previousPosition - previousCentroid).getDistance().toDouble() }
    .toFloat() / changes.size
  val zoom = if (previousDistance > 0f) currentDistance / previousDistance else 1f

  return PdfPagerTransform(
    centroid = currentCentroid,
    pan = currentCentroid - previousCentroid,
    zoom = zoom,
  )
}

private fun calculatePdfPagerPan(
  viewportSize: IntSize,
  centroid: Offset,
  previousZoom: Float,
  nextZoom: Float,
  previousPan: Offset,
  gesturePan: Offset,
): Offset {
  if (viewportSize.width <= 0 || viewportSize.height <= 0 || nextZoom <= 1f) {
    return Offset.Zero
  }

  val viewportCenter = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
  val anchorFromCenter = centroid - viewportCenter
  val zoomRatio = nextZoom / previousZoom.coerceAtLeast(1f)
  val nextPan = (previousPan + gesturePan) + (anchorFromCenter - previousPan) * (1f - zoomRatio)
  val maxPan = Offset(
    x = viewportSize.width * (nextZoom - 1f) / 2f,
    y = viewportSize.height * (nextZoom - 1f) / 2f,
  )

  return Offset(
    x = nextPan.x.coerceIn(-maxPan.x, maxPan.x),
    y = nextPan.y.coerceIn(-maxPan.y, maxPan.y),
  )
}

private fun Throwable.toPdfPagerError(): MaterializeError {
  if (this is CancellationException) throw this
  return MaterializeError.Unknown(
    message = "Pager viewer rendering failed",
    cause = this,
  )
}
