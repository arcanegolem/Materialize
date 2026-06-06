@file:OptIn(arcanegolem.materialize.core.MaterializeExperimentalApi::class)

package arcanegolem.materialize.viewer

import android.graphics.Bitmap
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.core.PdfPageRenderRequest
import arcanegolem.materialize.core.PdfPageTileRequest
import arcanegolem.materialize.core.PdfRenderResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/**
 * Tiled, bounded-memory lazy PDF viewer for Android-backed document sessions.
 *
 * This is the production-oriented primitive for custom Compose UI. It does not open documents by
 * itself; callers provide a [PdfDocumentSession] from their preferred source flow. The viewer:
 *
 * - lays pages out at their real zoomed height in a [LazyColumn],
 * - keeps pinch zoom anchored around the gesture centroid,
 * - renders low-resolution full-page bitmaps for continuity,
 * - renders high-resolution source tiles when zoom reaches [PdfLazyViewerConfig.tileActivationRenderScale],
 * - prefetches neighboring pages and tiles,
 * - cancels stale render effects when viewport or zoom state changes,
 * - bounds bitmap memory with [PdfLazyViewerConfig.pageCacheMaxPixels] and
 *   [PdfLazyViewerConfig.tileCacheMaxPixels].
 *
 * Example:
 *
 * ```kotlin
 * PdfLazyColumnViewer(
 *   document = document,
 *   modifier = Modifier.fillMaxSize(),
 *   config = PdfLazyViewerConfig(tileSizeSourcePx = 512),
 * )
 * ```
 *
 * @param document Open Android PDF document session.
 * @param modifier Modifier applied to the viewer root.
 * @param config Rendering, cache, zoom, tile, and prefetch configuration.
 * @param statusContent Optional status/header slot. Use this for custom controls such as reset,
 * page indicators, search buttons, or diagnostics.
 * @param loadingContent Content shown while page metadata is loading.
 * @param pageLoadingContent Content shown inside a page before any bitmap is available.
 */
@Composable
fun PdfLazyColumnViewer(
  document: PdfDocumentSession<Bitmap>,
  modifier: Modifier = Modifier,
  config: PdfLazyViewerConfig = PdfLazyViewerConfig(),
  statusContent: @Composable (
    metrics: PdfLazyViewerMetrics,
    error: MaterializeError?,
    reset: () -> Unit,
  ) -> Unit = { metrics, error, reset ->
    DefaultPdfLazyViewerStatus(metrics = metrics, error = error, reset = reset)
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
  val coroutineScope = rememberCoroutineScope()
  val context = LocalContext.current
  val listState = rememberLazyListState()
  val pageCache = remember(document.identifier, config.pageCacheMaxPixels) {
    PdfPixelBudgetCache<PdfRenderedPageKey>(maxPixels = config.pageCacheMaxPixels)
  }
  val tileCache = remember(document.identifier, config.tileCacheMaxPixels) {
    PdfPixelBudgetCache<PdfRenderedTileKey>(maxPixels = config.tileCacheMaxPixels)
  }
  val renderedPages = remember(document.identifier) { mutableStateMapOf<PdfRenderedPageKey, ImageBitmap>() }
  val renderedTiles = remember(document.identifier) { mutableStateMapOf<PdfRenderedTileKey, ImageBitmap>() }
  val pageRenderGeneration = remember(document.identifier) { AtomicInteger(0) }
  val tileRenderGeneration = remember(document.identifier) { AtomicInteger(0) }
  var pageInfos by remember(document.identifier) { mutableStateOf<List<PdfPageInfo>>(emptyList()) }
  var error by remember(document.identifier) { mutableStateOf<MaterializeError?>(null) }
  var zoom by remember(document.identifier) { mutableFloatStateOf(config.safeMinZoom) }
  var horizontalOffset by remember(document.identifier) { mutableFloatStateOf(0f) }
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  var isTransformGestureActive by remember { mutableStateOf(false) }

  val renderScale by remember(config, zoom) {
    derivedStateOf {
      pdfLazyViewerRenderScale(
        zoom = zoom,
        maxRenderScale = config.safeMaxRenderScale,
      )
    }
  }
  val fullPageRenderScale by remember(config, renderScale) {
    derivedStateOf { renderScale.coerceAtMost(config.safeFullPageMaxRenderScale) }
  }
  val visiblePageItems by remember {
    derivedStateOf {
      listState.layoutInfo.visibleItemsInfo
        .mapNotNull { itemInfo ->
          val pageIndex = itemInfo.key as? Int ?: return@mapNotNull null
          PdfVisiblePageItem(
            pageIndex = pageIndex,
            itemOffsetPx = itemInfo.offset,
            itemSizePx = itemInfo.size,
          )
        }
    }
  }
  val pagesToRender by remember(config, visiblePageItems, pageInfos) {
    derivedStateOf {
      neighboringPdfPages(
        visiblePages = visiblePageItems.map { it.pageIndex },
        pageCount = pageInfos.size,
        neighborPageCount = config.safeNeighborPageCount,
      )
    }
  }
  val visibleTileRequests by remember(config, renderScale, visiblePageItems, viewportSize, zoom, horizontalOffset, pageInfos) {
    derivedStateOf {
      if (renderScale < config.safeTileActivationRenderScale) {
        emptyList()
      } else {
        visiblePageItems
          .flatMap { visibleItem ->
            val pageInfo = pageInfos.getOrNull(visibleItem.pageIndex) ?: return@flatMap emptyList()
            pageInfo.buildVisibleTileRequests(
              listStateLayout = listState.layoutInfo,
              visibleItem = visibleItem,
              viewportSize = viewportSize,
              zoom = zoom,
              horizontalOffset = horizontalOffset,
              renderScale = renderScale,
              config = config,
              prefetchViewportCount = 0,
            )
          }
          .distinctBy { it.toPdfRenderedTileKey(renderScale) }
      }
    }
  }
  val prefetchedTileRequests by remember(config, renderScale, visiblePageItems, viewportSize, zoom, horizontalOffset, pageInfos) {
    derivedStateOf {
      if (renderScale < config.safeTileActivationRenderScale) {
        emptyList()
      } else {
        visiblePageItems
          .flatMap { visibleItem ->
            val pageInfo = pageInfos.getOrNull(visibleItem.pageIndex) ?: return@flatMap emptyList()
            pageInfo.buildVisibleTileRequests(
              listStateLayout = listState.layoutInfo,
              visibleItem = visibleItem,
              viewportSize = viewportSize,
              zoom = zoom,
              horizontalOffset = horizontalOffset,
              renderScale = renderScale,
              config = config,
              prefetchViewportCount = config.safeTilePrefetchViewportCount,
            )
          }
          .distinctBy { it.toPdfRenderedTileKey(renderScale) }
      }
    }
  }
  val tileRenderQueue by remember(visibleTileRequests, prefetchedTileRequests) {
    derivedStateOf {
      prioritizePdfTileRequests(
        visibleRequests = visibleTileRequests,
        prefetchedRequests = prefetchedTileRequests,
      )
    }
  }

  LaunchedEffect(document.identifier) {
    renderedPages.clear()
    renderedTiles.clear()
    pageCache.clear {}
    tileCache.clear {}

    val result = withContext(Dispatchers.IO) {
      runCatching {
        (0 until document.pageCount).mapNotNull { pageIndex ->
          document.pageInfo(pageIndex)
        }
      }
    }
    result
      .onSuccess { pageInfos = it }
      .onFailure { throwable -> error = throwable.toPdfLazyViewerError() }
  }

  LaunchedEffect(document.identifier, pagesToRender, fullPageRenderScale) {
    val generation = pageRenderGeneration.incrementAndGet()
    pagesToRender.forEach { pageIndex ->
      val key = PdfRenderedPageKey(pageIndex = pageIndex, renderScale = fullPageRenderScale)
      if (pageCache.contains(key) && renderedPages.containsKey(key)) return@forEach

      val result = withContext(Dispatchers.IO) {
        runCatching {
          document.renderPage(PdfPageRenderRequest(pageIndex = pageIndex, scale = fullPageRenderScale))
        }
      }

      result
        .onSuccess { renderResult ->
          if (generation != pageRenderGeneration.get()) return@onSuccess
          when (renderResult) {
            is PdfRenderResult.Failure -> error = renderResult.error
            is PdfRenderResult.Success -> {
              val bitmap = renderResult.image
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
        .onFailure { throwable -> error = throwable.toPdfLazyViewerError() }
    }
  }

  DisposableEffect(context, document.identifier) {
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    val callbacks = object : ComponentCallbacks2 {
      override fun onConfigurationChanged(newConfig: Configuration) = Unit

      override fun onLowMemory() {
        tileCache.clear { evictedKey -> renderedTiles.remove(evictedKey) }
        pageCache.trimTo(
          maxRemainingPixels = config.pageCacheMaxPixels / 2,
          onEvict = { evictedKey -> renderedPages.remove(evictedKey) },
        )
      }

      override fun onTrimMemory(level: Int) {
        when {
          level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
            tileCache.clear { evictedKey -> renderedTiles.remove(evictedKey) }
            pageCache.trimTo(
              maxRemainingPixels = config.pageCacheMaxPixels / 2,
              onEvict = { evictedKey -> renderedPages.remove(evictedKey) },
            )
          }
          level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
            level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
            tileCache.trimTo(
              maxRemainingPixels = config.tileCacheMaxPixels / 2,
              onEvict = { evictedKey -> renderedTiles.remove(evictedKey) },
            )
          }
        }
      }
    }
    context.applicationContext.registerComponentCallbacks(callbacks)
    onDispose {
      context.applicationContext.unregisterComponentCallbacks(callbacks)
    }
  }

  LaunchedEffect(document.identifier, tileRenderQueue, renderScale) {
    val generation = tileRenderGeneration.incrementAndGet()
    tileRenderQueue.forEach { queuedRequest ->
      val request = queuedRequest.request
      val key = request.toPdfRenderedTileKey(renderScale)
      if (tileCache.contains(key) && renderedTiles.containsKey(key)) return@forEach

      val result = withContext(Dispatchers.IO) {
        runCatching {
          document.renderTile(request)
        }
      }

      result
        .onSuccess { renderResult ->
          if (generation != tileRenderGeneration.get()) return@onSuccess
          when (renderResult) {
            is PdfRenderResult.Failure -> error = renderResult.error
            is PdfRenderResult.Success -> {
              val bitmap = renderResult.image
              renderedTiles[key] = bitmap.asImageBitmap()
              tileCache.put(
                key = key,
                pixels = bitmap.width * bitmap.height,
                onEvict = { evictedKey -> renderedTiles.remove(evictedKey) },
              )
              error = null
            }
          }
        }
        .onFailure { throwable -> error = throwable.toPdfLazyViewerError() }
    }
  }

  val metrics = PdfLazyViewerMetrics(
    zoom = zoom,
    renderScale = renderScale,
    cachedPages = renderedPages.size,
    cachedTiles = renderedTiles.size,
    pageCount = pageInfos.size,
  )

  Column(modifier = modifier.background(config.pageColorMode.viewerBackgroundColor)) {
    statusContent(metrics, error) {
      zoom = config.safeMinZoom
      horizontalOffset = 0f
      renderedTiles.clear()
      tileCache.clear {}
      coroutineScope.launch { listState.animateScrollToItem(0) }
    }

    if (pageInfos.isEmpty()) {
      loadingContent()
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxSize()
          .testTag("lazy-viewer-list")
          .clipToBounds()
          .onSizeChanged { viewportSize = it }
          .pointerInput(viewportSize, config) {
            detectPdfTransformGestures(
              onTransformGestureActiveChanged = { active ->
                isTransformGestureActive = active
              },
            ) { centroid, pan, gestureZoom ->
              applyPdfTransformGesture(
                viewportWidthPx = viewportSize.width,
                centroid = centroid,
                pan = pan,
                gestureZoom = gestureZoom,
                zoom = zoom,
                minZoom = config.safeMinZoom,
                maxZoom = config.safeMaxZoom,
                horizontalOffset = horizontalOffset,
                firstVisibleItemScrollOffsetPx = listState.firstVisibleItemScrollOffset,
                onHorizontalOffsetChanged = { horizontalOffset = it },
                onZoomChanged = { zoom = it },
                scrollBy = { delta ->
                  coroutineScope.launch {
                    listState.scrollBy(delta)
                  }
                },
              )
            }
          },
        verticalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = !isTransformGestureActive,
      ) {
        items(
          items = pageInfos,
          key = { it.pageIndex },
        ) { pageInfo ->
          val pageTileRequests = if (renderScale >= config.safeTileActivationRenderScale) {
            prefetchedTileRequests.filter { it.pageIndex == pageInfo.pageIndex }
          } else {
            emptyList()
          }
          LazyPdfPage(
            pageInfo = pageInfo,
            zoom = zoom,
            horizontalOffset = horizontalOffset,
            viewportWidthPx = viewportSize.width,
            backgroundImage = renderedPages[PdfRenderedPageKey(pageInfo.pageIndex, fullPageRenderScale)]
              ?: renderedPages[PdfRenderedPageKey(pageInfo.pageIndex, 1)],
            tileRequests = pageTileRequests,
            tileImages = pageTileRequests.associateWith { request ->
              renderedTiles[request.toPdfRenderedTileKey(renderScale)]
            },
            pageColorMode = config.pageColorMode,
            pageLoadingContent = pageLoadingContent,
          )
        }
      }
    }
  }
}

@Composable
private fun DefaultPdfLazyViewerStatus(
  metrics: PdfLazyViewerMetrics,
  error: MaterializeError?,
  reset: () -> Unit,
) {
  Surface(color = Color.White, tonalElevation = 2.dp) {
    Column(Modifier.fillMaxWidth().padding(12.dp).testTag("lazy-viewer-status")) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("LazyColumn pinch viewer", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "zoom ${(metrics.zoom * 100f).roundToInt()}% | render ${metrics.renderScale}x | pages ${metrics.cachedPages} | tiles ${metrics.cachedTiles}",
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

@Composable
private fun LazyPdfPage(
  pageInfo: PdfPageInfo,
  zoom: Float,
  horizontalOffset: Float,
  viewportWidthPx: Int,
  backgroundImage: ImageBitmap?,
  tileRequests: List<PdfPageTileRequest>,
  tileImages: Map<PdfPageTileRequest, ImageBitmap?>,
  pageColorMode: PdfPageColorMode,
  pageLoadingContent: @Composable () -> Unit,
) {
  val density = LocalDensity.current
  val baseWidthPx = viewportWidthPx.coerceAtLeast(1).toFloat()
  val baseScale = baseWidthPx / pageInfo.widthPx
  val baseHeightPx = baseWidthPx * pageInfo.heightPx / pageInfo.widthPx
  val itemHeightPx = baseHeightPx * zoom.coerceAtLeast(1f)
  val baseWidthDp = with(density) { baseWidthPx.toDp() }
  val baseHeightDp = with(density) { baseHeightPx.toDp() }
  val itemHeightDp = with(density) { itemHeightPx.toDp() }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(itemHeightDp)
      .clipToBounds(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Box(
      modifier = Modifier
        .width(baseWidthDp)
        .height(baseHeightDp)
        .graphicsLayer(
          scaleX = zoom,
          scaleY = zoom,
          translationX = horizontalOffset,
          transformOrigin = TransformOrigin(0.5f, 0f),
        )
        .background(pageColorMode.pageBackgroundColor, RoundedCornerShape(4.dp)),
      contentAlignment = Alignment.TopStart,
    ) {
      if (backgroundImage == null && tileImages.values.none { it != null }) {
        pageLoadingContent()
      }

      backgroundImage?.let { image ->
        Image(
          bitmap = image,
          contentDescription = "PDF page ${pageInfo.pageIndex + 1}",
          contentScale = ContentScale.FillBounds,
          colorFilter = pageColorMode.pageColorFilter(),
          modifier = Modifier
            .width(baseWidthDp)
            .height(baseHeightDp),
        )
      }

      tileRequests.forEach { request ->
        val tileImage = tileImages[request] ?: return@forEach
        val tileLeftDp = with(density) { (request.sourceRect.left * baseScale).toDp() }
        val tileTopDp = with(density) { (request.sourceRect.top * baseScale).toDp() }
        val tileWidthDp = with(density) { (request.sourceRect.width * baseScale).toDp() }
        val tileHeightDp = with(density) { (request.sourceRect.height * baseScale).toDp() }

        Image(
          bitmap = tileImage,
          contentDescription = "PDF page ${pageInfo.pageIndex + 1} high resolution tile",
          contentScale = ContentScale.FillBounds,
          colorFilter = pageColorMode.pageColorFilter(),
          modifier = Modifier
            .offset(x = tileLeftDp, y = tileTopDp)
            .width(tileWidthDp)
            .height(tileHeightDp),
        )
      }
    }
  }
}

private fun PdfPageInfo.buildVisibleTileRequests(
  listStateLayout: LazyListLayoutInfo,
  visibleItem: PdfVisiblePageItem,
  viewportSize: IntSize,
  zoom: Float,
  horizontalOffset: Float,
  renderScale: Int,
  config: PdfLazyViewerConfig,
  prefetchViewportCount: Int,
): List<PdfPageTileRequest> {
  return buildVisiblePdfTileRequestsForViewport(
    pageInfo = this,
    itemOffsetPx = visibleItem.itemOffsetPx,
    itemSizePx = visibleItem.itemSizePx,
    viewportStartOffsetPx = listStateLayout.viewportStartOffset,
    viewportEndOffsetPx = listStateLayout.viewportEndOffset,
    viewportWidthPx = viewportSize.width,
    zoom = zoom,
    horizontalOffsetPx = horizontalOffset,
    renderScale = renderScale,
    tileSizeSourcePx = config.safeTileSizeSourcePx,
    sourcePaddingScreenPx = config.sourcePaddingScreenPx,
    prefetchViewportCount = prefetchViewportCount,
  )
}

private suspend fun PointerInputScope.detectPdfTransformGestures(
  onTransformGestureActiveChanged: (Boolean) -> Unit,
  onGesture: (centroid: Offset, pan: Offset, zoom: Float) -> Unit,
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
          val transform = event.changes.calculatePdfPointerTransform()

          if (transform != null && (transform.pan != Offset.Zero || transform.zoom != 1f)) {
            onGesture(transform.centroid, transform.pan, transform.zoom)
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

private data class PdfPointerTransform(
  val centroid: Offset,
  val pan: Offset,
  val zoom: Float,
)

private fun List<androidx.compose.ui.input.pointer.PointerInputChange>.calculatePdfPointerTransform(): PdfPointerTransform? {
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

  return PdfPointerTransform(
    centroid = currentCentroid,
    pan = currentCentroid - previousCentroid,
    zoom = zoom,
  )
}

private fun applyPdfTransformGesture(
  viewportWidthPx: Int,
  centroid: Offset,
  pan: Offset,
  gestureZoom: Float,
  zoom: Float,
  minZoom: Float,
  maxZoom: Float,
  horizontalOffset: Float,
  firstVisibleItemScrollOffsetPx: Int,
  onHorizontalOffsetChanged: (Float) -> Unit,
  onZoomChanged: (Float) -> Unit,
  scrollBy: (Float) -> Unit,
) {
  val nextZoom = (zoom * gestureZoom).coerceIn(minZoom, maxZoom)
  val verticalScrollDelta = calculatePdfZoomScrollDelta(
    firstVisibleItemScrollOffsetPx = firstVisibleItemScrollOffsetPx,
    centroidY = centroid.y,
    previousZoom = zoom,
    nextZoom = nextZoom,
    panY = pan.y,
  )

  onHorizontalOffsetChanged(
    calculatePdfZoomedHorizontalOffset(
      viewportWidthPx = viewportWidthPx,
      centroidX = centroid.x,
      previousZoom = zoom,
      nextZoom = nextZoom,
      previousOffsetPx = horizontalOffset,
      panX = pan.x,
    )
  )
  onZoomChanged(nextZoom)
  scrollBy(verticalScrollDelta)
}

private fun Throwable.toPdfLazyViewerError(): MaterializeError {
  if (this is CancellationException) throw this
  return MaterializeError.Unknown(
    message = "Lazy viewer rendering failed",
    cause = this,
  )
}
