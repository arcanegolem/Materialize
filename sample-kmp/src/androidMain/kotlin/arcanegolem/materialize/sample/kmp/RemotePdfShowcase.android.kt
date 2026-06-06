@file:OptIn(arcanegolem.materialize.core.MaterializeExperimentalApi::class)

package arcanegolem.materialize.sample.kmp

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arcanegolem.materialize.android.AndroidPdfDocumentInteractor
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfDocumentSession
import arcanegolem.materialize.core.PdfOpenResult
import arcanegolem.materialize.core.PdfPageInfo
import arcanegolem.materialize.core.PdfPageRenderRequest
import arcanegolem.materialize.core.PdfRenderResult
import arcanegolem.materialize.providers.PdfProvider
import arcanegolem.materialize.viewer.PdfHorizontalPagerViewer
import arcanegolem.materialize.viewer.PdfLazyColumnViewer
import arcanegolem.materialize.viewer.PdfLazyViewerConfig
import arcanegolem.materialize.viewer.PdfPageColorMode
import arcanegolem.materialize.viewer.PdfPagerViewerConfig
import arcanegolem.materialize.viewer.PdfPixelBudgetCache
import arcanegolem.materialize.viewer.PdfRenderedPageKey
import arcanegolem.materialize.viewer.PdfVerticalPagerViewer
import arcanegolem.materialize.viewer.neighboringPdfPages
import arcanegolem.materialize.viewer.pdfLazyViewerRenderScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
actual fun PlatformRemotePdfShowcase(modifier: Modifier) {
  val context = LocalContext.current.applicationContext
  val interactor = remember(context) { AndroidPdfDocumentInteractor(context) }
  var selectedTab by remember { mutableStateOf(0) }
  var retryKey by remember { mutableStateOf(0) }

  val openState by produceState<RemoteOpenState>(RemoteOpenState.Loading, retryKey) {
    value = RemoteOpenState.Loading
    val result = withContext(Dispatchers.IO) {
      interactor.open(
        PdfProvider.UrlProvider(
          url = RemotePdfUrl,
          bitmapScale = 1,
          identifier = "remote-ushakov-2025",
          headers = mapOf("User-Agent" to "MaterializeSample/1.0 Android PDF Viewer"),
        )
      )
    }
    value = when (result) {
      is PdfOpenResult.Failure -> RemoteOpenState.Failure(result.error)
      is PdfOpenResult.Success -> RemoteOpenState.Success(result.document)
    }
  }

  DisposableEffect(openState) {
    val stateToClose = openState
    onDispose {
      (stateToClose as? RemoteOpenState.Success)?.document?.close()
    }
  }

  Column(modifier = modifier.background(Color(0xFFF7F8FA))) {
    PrimaryTabRow(selectedTabIndex = selectedTab) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text("Library") },
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text("Custom") },
      )
      Tab(
        selected = selectedTab == 2,
        onClick = { selectedTab = 2 },
        text = { Text("Pager") },
      )
    }

    when (val state = openState) {
      RemoteOpenState.Loading -> LoadingRemotePdf(modifier = Modifier.weight(1f))
      is RemoteOpenState.Failure -> RemotePdfError(
        error = state.error,
        onRetry = { retryKey += 1 },
        modifier = Modifier.weight(1f),
      )
      is RemoteOpenState.Success -> when (selectedTab) {
        0 -> PdfLazyColumnViewer(
          document = state.document,
          modifier = Modifier.weight(1f).testTag("remote-library-lazy-viewer"),
          config = PdfLazyViewerConfig(
            pageCacheMaxPixels = 24_000_000,
            tileCacheMaxPixels = 64_000_000,
            tileSizeSourcePx = 512,
            tilePrefetchViewportCount = 1,
            pageColorMode = PdfPageColorMode.Night,
          ),
        )
        1 -> CustomReaderLazyColumn(
          document = state.document,
          modifier = Modifier.weight(1f).testTag("remote-custom-lazy-viewer"),
        )
        else -> PagerReader(
          document = state.document,
          modifier = Modifier.weight(1f).testTag("remote-pager-viewer"),
        )
      }
    }
  }
}

private sealed interface RemoteOpenState {
  data object Loading : RemoteOpenState
  data class Success(val document: PdfDocumentSession<Bitmap>) : RemoteOpenState
  data class Failure(val error: MaterializeError) : RemoteOpenState
}

@Composable
private fun LoadingRemotePdf(modifier: Modifier) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      CircularProgressIndicator()
      Spacer(Modifier.height(12.dp))
      Text("Opening remote PDF", style = MaterialTheme.typography.bodyMedium)
    }
  }
}

@Composable
private fun RemotePdfError(
  error: MaterializeError,
  onRetry: () -> Unit,
  modifier: Modifier,
) {
  Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(error.message, style = MaterialTheme.typography.bodyLarge, color = Color(0xFF9F1239))
      Spacer(Modifier.height(12.dp))
      Button(onClick = onRetry) {
        Text("Retry")
      }
    }
  }
}

@Composable
private fun CustomReaderLazyColumn(
  document: PdfDocumentSession<Bitmap>,
  modifier: Modifier,
) {
  val coroutineScope = rememberCoroutineScope()
  val listState = rememberLazyListState()
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  var zoom by remember { mutableFloatStateOf(1f) }
  var nightMode by remember { mutableStateOf(false) }
  val pageInfos by rememberPageInfos(document)
  val renderScale by remember { derivedStateOf { pdfLazyViewerRenderScale(zoom, maxRenderScale = 4) } }
  val renderedPages = remember(document.identifier) { mutableStateMapOf<PdfRenderedPageKey, ImageBitmap>() }
  val pageCache = remember(document.identifier) { PdfPixelBudgetCache<PdfRenderedPageKey>(maxPixels = 48_000_000) }
  val visiblePages by remember {
    derivedStateOf {
      listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Int }
    }
  }
  val pagesToRender by remember(pageInfos) {
    derivedStateOf {
      neighboringPdfPages(
        visiblePages = visiblePages.ifEmpty { listOf(0) },
        pageCount = pageInfos.size,
        neighborPageCount = 2,
      )
    }
  }

  LaunchedEffect(document.identifier, pagesToRender, renderScale) {
    pagesToRender.forEach { pageIndex ->
      val key = PdfRenderedPageKey(pageIndex = pageIndex, renderScale = renderScale)
      if (pageCache.contains(key) && renderedPages.containsKey(key)) return@forEach

      when (val result = withContext(Dispatchers.IO) {
        document.renderPage(PdfPageRenderRequest(pageIndex = pageIndex, scale = renderScale))
      }) {
        is PdfRenderResult.Failure -> Unit
        is PdfRenderResult.Success -> {
          val bitmap = result.image
          renderedPages[key] = bitmap.asImageBitmap()
          pageCache.put(
            key = key,
            pixels = bitmap.width * bitmap.height,
            onEvict = { evictedKey -> renderedPages.remove(evictedKey) },
          )
        }
      }
    }
  }

  Column(modifier = modifier.background(if (nightMode) Color(0xFF111827) else Color(0xFFE5E7EB))) {
    ReaderControls(
      title = "Custom reader",
      subtitle = "Headless renderPage + custom LazyColumn controls",
      page = listState.firstVisibleItemIndex + 1,
      pageCount = pageInfos.size,
      zoom = zoom,
      onZoomOut = { zoom = (zoom - 0.25f).coerceAtLeast(1f) },
      onZoomIn = { zoom = (zoom + 0.25f).coerceAtMost(4f) },
      onReset = {
        zoom = 1f
        coroutineScope.launch { listState.animateScrollToItem(0) }
      },
      trailing = {
        FilterChip(
          selected = nightMode,
          onClick = { nightMode = !nightMode },
          label = { Text("Night") },
        )
      },
    )

    if (pageInfos.isEmpty()) {
      LoadingRemotePdf(modifier = Modifier.weight(1f))
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .onSizeChanged { viewportSize = it }
          .testTag("remote-custom-lazy-list"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        items(pageInfos, key = { it.pageIndex }) { pageInfo ->
          val image = renderedPages[PdfRenderedPageKey(pageInfo.pageIndex, renderScale)]
            ?: renderedPages[PdfRenderedPageKey(pageInfo.pageIndex, 1)]
          RenderedPageCard(
            pageInfo = pageInfo,
            image = image,
            zoom = zoom,
            viewportWidthPx = viewportSize.width,
            nightMode = nightMode,
          )
        }
      }
    }
  }
}

@Composable
private fun PagerReader(
  document: PdfDocumentSession<Bitmap>,
  modifier: Modifier,
) {
  var horizontal by remember { mutableStateOf(true) }
  val config = remember {
    PdfPagerViewerConfig(
      maxZoom = 6f,
      maxRenderScale = 4,
      neighborPageCount = 1,
      pageCacheMaxPixels = 32_000_000,
      pageColorMode = PdfPageColorMode.Night,
    )
  }

  Column(modifier = modifier.background(Color(0xFF0F172A))) {
    Surface(color = Color.White, tonalElevation = 2.dp) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(Modifier.weight(1f)) {
          Text("Library pager primitives", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Same headless session, switchable HorizontalPager / VerticalPager",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF4B5563),
          )
        }
        FilterChip(
          selected = horizontal,
          onClick = { horizontal = true },
          label = { Text("Horizontal") },
        )
        FilterChip(
          selected = !horizontal,
          onClick = { horizontal = false },
          label = { Text("Vertical") },
        )
      }
    }

    if (horizontal) {
      PdfHorizontalPagerViewer(
        document = document,
        modifier = Modifier.weight(1f).testTag("remote-horizontal-pager"),
        config = config,
      )
    } else {
      PdfVerticalPagerViewer(
        document = document,
        modifier = Modifier.weight(1f).testTag("remote-vertical-pager"),
        config = config,
      )
    }
  }
}

@Composable
private fun rememberPageInfos(document: PdfDocumentSession<Bitmap>) =
  produceState<List<PdfPageInfo>>(emptyList(), document.identifier) {
    value = withContext(Dispatchers.IO) {
      (0 until document.pageCount).mapNotNull { pageIndex -> document.pageInfo(pageIndex) }
    }
  }

@Composable
private fun ReaderControls(
  title: String,
  subtitle: String,
  page: Int,
  pageCount: Int,
  zoom: Float,
  onZoomOut: () -> Unit,
  onZoomIn: () -> Unit,
  onReset: () -> Unit,
  trailing: @Composable () -> Unit,
) {
  Surface(color = Color.White, tonalElevation = 2.dp) {
    Column(Modifier.fillMaxWidth().padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "$subtitle | page ${page.coerceAtLeast(1)}/${pageCount.coerceAtLeast(1)} | zoom ${(zoom * 100).roundToInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF4B5563),
          )
        }
        trailing()
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TextButton(onClick = onZoomOut, enabled = zoom > 1f) { Text("-") }
        Slider(
          value = zoom,
          onValueChange = {},
          enabled = false,
          valueRange = 1f..4f,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onZoomIn, enabled = zoom < 4f) { Text("+") }
        TextButton(onClick = onReset) { Text("Reset") }
      }
    }
  }
}

@Composable
private fun RenderedPageCard(
  pageInfo: PdfPageInfo,
  image: ImageBitmap?,
  zoom: Float,
  viewportWidthPx: Int,
  nightMode: Boolean,
) {
  val density = LocalDensity.current
  val baseWidthPx = viewportWidthPx.coerceAtLeast(1).toFloat()
  val baseHeightPx = baseWidthPx * pageInfo.heightPx / pageInfo.widthPx
  val itemHeightDp = with(density) { (baseHeightPx * zoom.coerceAtLeast(1f)).toDp() }
  val baseWidthDp = with(density) { baseWidthPx.toDp() }
  val baseHeightDp = with(density) { baseHeightPx.toDp() }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(itemHeightDp)
      .clipToBounds(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Surface(
      color = if (nightMode) Color(0xFF030712) else Color.White,
      shape = RoundedCornerShape(4.dp),
      shadowElevation = 2.dp,
      modifier = Modifier
        .width(baseWidthDp)
        .height(baseHeightDp)
        .graphicsLayer(
          scaleX = zoom,
          scaleY = zoom,
          transformOrigin = TransformOrigin(0.5f, 0f),
        ),
    ) {
      if (image == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(strokeWidth = 2.dp)
        }
      } else {
        Image(
          bitmap = image,
          contentDescription = "Remote PDF page ${pageInfo.pageIndex + 1}",
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
        if (nightMode) {
          Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        }
      }
    }
  }
}
