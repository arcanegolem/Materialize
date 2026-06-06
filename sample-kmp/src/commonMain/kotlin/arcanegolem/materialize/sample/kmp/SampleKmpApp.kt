package arcanegolem.materialize.sample.kmp

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import arcanegolem.materialize.core.PdfDocumentSource
import arcanegolem.materialize.viewer.MaterializePdfViewer
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SampleKmpApp(
  modifier: Modifier = Modifier,
  controller: PdfDemoController = rememberPdfDemoController(),
) {
  MaterialTheme {
    val backStack = rememberNavBackStack(
      sampleNavigationSavedStateConfiguration,
      SampleRoute.Menu,
    )

    NavDisplay(
      backStack = backStack,
      modifier = modifier.fillMaxSize(),
      entryProvider = entryProvider {
        entry<SampleRoute.Menu> {
          SampleMenuScreen(
            onOpenApiDemo = { backStack.add(SampleRoute.ApiDemo) },
            onOpenRemotePdfShowcase = { backStack.add(SampleRoute.RemotePdfShowcase) },
            onOpenCachedRemotePdf = { backStack.add(SampleRoute.CachedRemotePdf) },
          )
        }
        entry<SampleRoute.ApiDemo> {
          PdfApiDemoScreen(
            controller = controller,
            onBack = { backStack.removeLastOrNull() },
          )
        }
        entry<SampleRoute.RemotePdfShowcase> {
          RemotePdfShowcaseRoute(
            onBack = { backStack.removeLastOrNull() },
          )
        }
        entry<SampleRoute.CachedRemotePdf> {
          CachedRemotePdfRoute(
            onBack = { backStack.removeLastOrNull() },
          )
        }
      },
    )
  }
}

@Serializable
private sealed interface SampleRoute : NavKey {
  @Serializable
  data object Menu : SampleRoute

  @Serializable
  data object ApiDemo : SampleRoute

  @Serializable
  data object RemotePdfShowcase : SampleRoute

  @Serializable
  data object CachedRemotePdf : SampleRoute
}

private val sampleNavigationSavedStateConfiguration = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) {
      subclass(SampleRoute.Menu::class, SampleRoute.Menu.serializer())
      subclass(SampleRoute.ApiDemo::class, SampleRoute.ApiDemo.serializer())
      subclass(SampleRoute.RemotePdfShowcase::class, SampleRoute.RemotePdfShowcase.serializer())
      subclass(SampleRoute.CachedRemotePdf::class, SampleRoute.CachedRemotePdf.serializer())
    }
  }
}

@Composable
private fun SampleMenuScreen(
  onOpenApiDemo: () -> Unit,
  onOpenRemotePdfShowcase: () -> Unit,
  onOpenCachedRemotePdf: () -> Unit,
) {
  val entries = listOf(
    SampleMenuEntry(
      title = "PDF API sample",
      subtitle = "Open the bundled PDF and exercise every programmatic API.",
      onClick = onOpenApiDemo,
    ),
    SampleMenuEntry(
      title = "Remote PDF renderers",
      subtitle = "Use a URL source with library, custom LazyColumn, and pager-style renderers.",
      onClick = onOpenRemotePdfShowcase,
    ),
    SampleMenuEntry(
      title = "Cached remote PDF",
      subtitle = "Download the remote PDF once, save it to a custom cache, then reopen from cache.",
      onClick = onOpenCachedRemotePdf,
    ),
  )

  Scaffold { paddingValues ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFFF7F8FA))
        .padding(paddingValues)
        .padding(16.dp)
        .testTag("sample-menu"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
          Text("Materialize KMP Sample", style = MaterialTheme.typography.headlineSmall)
          Spacer(Modifier.height(6.dp))
          Text(
            text = "Choose a PDF workflow to inspect.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF4B5563),
          )
        }
      }
      items(entries) { entry ->
        ElevatedCard(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = entry.onClick),
          colors = CardDefaults.elevatedCardColors(containerColor = Color.White),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              color = Color(0xFFEFF6FF),
              shape = RoundedCornerShape(8.dp),
            ) {
              Icon(
                Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = Color(0xFF1D4ED8),
                modifier = Modifier.padding(10.dp).size(24.dp),
              )
            }
            Column(Modifier.weight(1f)) {
              Text(entry.title, style = MaterialTheme.typography.titleMedium)
              Spacer(Modifier.height(4.dp))
              Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4B5563))
            }
          }
        }
      }
    }
  }
}

private data class SampleMenuEntry(
  val title: String,
  val subtitle: String,
  val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfApiDemoScreen(
  controller: PdfDemoController,
  onBack: () -> Unit,
) {
  val state by controller.state
  var showControls by remember { mutableStateOf(false) }
  var selectedTab by remember { mutableStateOf(0) }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  LaunchedEffect(Unit) {
    controller.openSample()
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    bottomBar = {
      if (selectedTab == 0) {
        SampleBottomBar(
          state = state,
          onOpenControls = { showControls = true },
          onRenderFullPage = controller::renderFullPage,
          onRenderTile = controller::renderTile,
        )
      }
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
        .background(Color(0xFFF7F8FA))
    ) {
      Header(
        state = state,
        onBack = onBack,
        onOpenSample = controller::openSample,
        onCloseDocument = controller::closeDocument,
        onPreviousPage = controller::previousPage,
        onNextPage = controller::nextPage,
      )
      PrimaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text("API lab") },
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("Lazy viewer") },
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text("Common viewer") },
        )
      }
      if (selectedTab == 0) {
        RenderPreview(state = state, modifier = Modifier.weight(1f))
        Diagnostics(state = state, onClearError = controller::clearError)
      } else if (selectedTab == 1) {
        PlatformPdfLazyColumnExample(modifier = Modifier.weight(1f).testTag("lazy-viewer-tab-content"))
      } else {
        CommonEntryPointViewerExample(modifier = Modifier.weight(1f))
      }
    }
  }

  if (showControls) {
    ModalBottomSheet(
      sheetState = sheetState,
      onDismissRequest = { showControls = false },
    ) {
      ControlsSheet(
        state = state,
        controller = controller,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
      )
    }
  }
}

@Composable
expect fun PlatformPdfLazyColumnExample(modifier: Modifier = Modifier)

@Composable
expect fun PlatformRemotePdfShowcase(modifier: Modifier = Modifier)

@Composable
expect fun PlatformCachedRemotePdfExample(modifier: Modifier = Modifier)

/**
 * Returns a platform-backed sample source used by the common-entry-point tab.
 *
 * The tab itself lives in common code and calls [MaterializePdfViewer] directly. This expect only
 * supplies platform data for the bundled sample document.
 */
@Composable
expect fun rememberPlatformSamplePdfSource(): PdfDocumentSource?

@Composable
private fun CommonEntryPointViewerExample(modifier: Modifier) {
  val source = rememberPlatformSamplePdfSource()

  if (source == null) {
    Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
      Text("No platform sample source is available.")
    }
  } else {
    MaterializePdfViewer(
      source = source,
      modifier = modifier.testTag("common-entry-viewer"),
      errorContent = { error, retry ->
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(error.message)
          Spacer(Modifier.height(12.dp))
          Button(onClick = retry) {
            Text("Retry")
          }
        }
      },
    )
  }
}

@Composable
private fun RemotePdfShowcaseRoute(onBack: () -> Unit) {
  Column(Modifier.fillMaxSize().background(Color(0xFFF7F8FA))) {
    Surface(color = Color.White, tonalElevation = 1.dp) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(Modifier.weight(1f)) {
          Text("Remote PDF renderers", style = MaterialTheme.typography.titleLarge)
          Text(
            text = RemotePdfUrl,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF4B5563),
          )
        }
      }
    }
    PlatformRemotePdfShowcase(modifier = Modifier.weight(1f).testTag("remote-pdf-showcase"))
  }
}

@Composable
private fun CachedRemotePdfRoute(onBack: () -> Unit) {
  Column(Modifier.fillMaxSize().background(Color(0xFFF7F8FA))) {
    Surface(color = Color.White, tonalElevation = 1.dp) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(Modifier.weight(1f)) {
          Text("Cached remote PDF", style = MaterialTheme.typography.titleLarge)
          Text(
            text = RemotePdfUrl,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF4B5563),
          )
        }
      }
    }
    PlatformCachedRemotePdfExample(modifier = Modifier.weight(1f).testTag("cached-remote-pdf"))
  }
}

internal const val RemotePdfUrl: String = "https://ndt-plus.ru/book_archive/010_Ushakov_2025.pdf"

@Composable
private fun Header(
  state: PdfDemoState,
  onBack: () -> Unit,
  onOpenSample: () -> Unit,
  onCloseDocument: () -> Unit,
  onPreviousPage: () -> Unit,
  onNextPage: () -> Unit,
) {
  Surface(color = Color.White, tonalElevation = 1.dp) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text("Materialize KMP PDF API Sample", style = MaterialTheme.typography.titleLarge)
      }
      Spacer(Modifier.height(6.dp))
      Text(state.status, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4B5563))
      Spacer(Modifier.height(12.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(onClick = onOpenSample, enabled = !state.isBusy) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Open")
        }
        OutlinedButton(onClick = onCloseDocument, enabled = state.isOpen && !state.isBusy) {
          Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Close")
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onPreviousPage, enabled = state.isOpen && !state.isBusy) {
          Icon(Icons.Default.Remove, contentDescription = "Previous page")
        }
        Text(
          text = "${state.pageIndex + 1}/${state.pageCount.coerceAtLeast(1)}",
          style = MaterialTheme.typography.titleMedium,
        )
        IconButton(onClick = onNextPage, enabled = state.isOpen && !state.isBusy) {
          Icon(Icons.Default.Add, contentDescription = "Next page")
        }
      }
    }
  }
}

@Composable
private fun RenderPreview(
  state: PdfDemoState,
  modifier: Modifier = Modifier,
) {
  var zoom by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }

  LaunchedEffect(state.lastRequest, state.lastImageSize) {
    zoom = 1f
    offset = Offset.Zero
  }

  val clampedOffset = offset.coerceForZoom(zoom, viewportSize)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(12.dp)
      .background(Color(0xFFE5E7EB), RoundedCornerShape(8.dp))
      .clipToBounds()
      .onSizeChanged { viewportSize = it }
      .pointerInput(state.lastImage) {
        if (state.lastImage == null) return@pointerInput

        detectTransformGestures { _, pan, gestureZoom, _ ->
          val nextZoom = (zoom * gestureZoom).coerceIn(1f, 6f)
          zoom = nextZoom
          offset = if (nextZoom <= 1f) {
            Offset.Zero
          } else {
            (offset + pan).coerceForZoom(nextZoom, viewportSize)
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    val image = state.lastImage
    if (image == null) {
      Text(
        text = if (state.isBusy) "Working..." else "No rendered bitmap yet",
        style = MaterialTheme.typography.bodyLarge,
        color = Color(0xFF4B5563),
      )
    } else {
      Image(
        bitmap = image,
        contentDescription = "Rendered PDF output",
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .padding(12.dp)
          .graphicsLayer(
            scaleX = zoom,
            scaleY = zoom,
            translationX = clampedOffset.x,
            translationY = clampedOffset.y,
          ),
      )
      Surface(
        color = Color.White.copy(alpha = 0.9f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Pinch ${zoom.toZoomLabel()}", style = MaterialTheme.typography.labelMedium)
          TextButton(
            onClick = {
              zoom = 1f
              offset = Offset.Zero
            },
            enabled = zoom > 1f,
          ) {
            Text("Reset")
          }
        }
      }
    }
  }
}

@Composable
private fun Diagnostics(
  state: PdfDemoState,
  onClearError: () -> Unit,
) {
  Surface(color = Color.White, tonalElevation = 1.dp) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
      MetadataRow("Document", state.documentIdentifier ?: "none")
      MetadataRow("Page info", state.pageInfo?.let { "${it.widthPx}x${it.heightPx}px" } ?: "unknown")
      MetadataRow("Last image", state.lastImageSize.ifBlank { "none" })
      MetadataRow("Tile grid", "${state.tileCount} generated requests")
      MetadataRow("Last request", state.lastRequest)

      state.error?.let { error ->
        Spacer(Modifier.height(10.dp))
        Surface(color = Color(0xFFFFF1F2), shape = RoundedCornerShape(8.dp)) {
          Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
              text = "Error: ${error.code}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = Color(0xFF9F1239),
            )
            Text(error.message, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF9F1239))
            Text(
              text = "Retryable: ${error.retryable}",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF9F1239),
            )
            TextButton(onClick = onClearError) {
              Text("Clear")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetadataRow(label: String, value: String) {
  Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = Color(0xFF374151),
      modifier = Modifier.width(92.dp),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      color = Color(0xFF4B5563),
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun SampleBottomBar(
  state: PdfDemoState,
  onOpenControls: () -> Unit,
  onRenderFullPage: () -> Unit,
  onRenderTile: () -> Unit,
) {
  Surface(color = Color.White, tonalElevation = 4.dp) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        onClick = onRenderFullPage,
        enabled = state.isOpen && !state.isBusy,
        modifier = Modifier.weight(1f),
      ) {
        Text("Full")
      }
      Button(
        onClick = onRenderTile,
        enabled = state.isOpen && !state.isBusy,
        modifier = Modifier.weight(1f),
      ) {
        Text("Tile")
      }
      IconButton(onClick = onOpenControls) {
        Icon(Icons.Default.Settings, contentDescription = "Document API controls")
      }
    }
  }
}

@Composable
private fun ControlsSheet(
  state: PdfDemoState,
  controller: PdfDemoController,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text("Document API", style = MaterialTheme.typography.titleLarge)
    ActionRows(state = state, controller = controller)
    HorizontalDivider()
    StepSlider(
      label = "renderPage scale",
      value = state.renderScale.toFloat(),
      valueRange = 1f..4f,
      steps = 2,
      valueText = "${state.renderScale}x",
      onValueChange = { controller.setRenderScale(it.toInt().coerceIn(1, 4)) },
    )
    StepSlider(
      label = "Tile size",
      value = state.tileSizePx.toFloat(),
      valueRange = 128f..1024f,
      steps = 6,
      valueText = "${state.tileSizePx}px",
      onValueChange = { controller.setTileSize(it.toInt()) },
    )
    StepSlider(
      label = "Tile render scale",
      value = state.tileRenderScale,
      valueRange = 0.5f..4f,
      steps = 6,
      valueText = "${state.tileRenderScale}x",
      onValueChange = controller::setTileRenderScale,
    )
    HorizontalDivider()
    Text("Tile source rectangle", style = MaterialTheme.typography.titleMedium)
    StepSlider("Left", state.sourceLeftFraction, 0f..1f, 9, percent(state.sourceLeftFraction), controller::setSourceLeftFraction)
    StepSlider("Top", state.sourceTopFraction, 0f..1f, 9, percent(state.sourceTopFraction), controller::setSourceTopFraction)
    StepSlider("Width", state.sourceWidthFraction, 0.05f..1f, 18, percent(state.sourceWidthFraction), controller::setSourceWidthFraction)
    StepSlider("Height", state.sourceHeightFraction, 0.05f..1f, 18, percent(state.sourceHeightFraction), controller::setSourceHeightFraction)
    Spacer(Modifier.height(24.dp))
  }
}

@Composable
private fun ActionRows(
  state: PdfDemoState,
  controller: PdfDemoController,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(onClick = controller::refreshPageInfo, enabled = state.isOpen && !state.isBusy, modifier = Modifier.weight(1f)) {
        Text("Page info")
      }
      OutlinedButton(onClick = controller::generateTileGrid, enabled = state.isOpen && !state.isBusy, modifier = Modifier.weight(1f)) {
        Text("Grid")
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(onClick = controller::renderFirstGridTile, enabled = state.isOpen && !state.isBusy, modifier = Modifier.weight(1f)) {
        Text("Grid tile")
      }
      OutlinedButton(onClick = controller::renderOutOfRangePage, enabled = state.isOpen && !state.isBusy, modifier = Modifier.weight(1f)) {
        Text("Bad page")
      }
    }
  }
}

@Composable
private fun StepSlider(
  label: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  steps: Int,
  valueText: String,
  onValueChange: (Float) -> Unit,
) {
  Column {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.labelLarge)
      Text(valueText, style = MaterialTheme.typography.labelLarge, color = Color(0xFF2563EB))
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      steps = steps,
    )
  }
}

private fun percent(value: Float): String = "${(value * 100f).toInt()}%"

private fun Float.toZoomLabel(): String = "${(this * 100f).toInt()}%"

private fun Offset.coerceForZoom(
  zoom: Float,
  viewportSize: IntSize,
): Offset {
  if (zoom <= 1f || viewportSize.width <= 0 || viewportSize.height <= 0) {
    return Offset.Zero
  }

  val maxX = viewportSize.width * (zoom - 1f) / 2f
  val maxY = viewportSize.height * (zoom - 1f) / 2f
  return Offset(
    x = x.coerceIn(-maxX, maxX),
    y = y.coerceIn(-maxY, maxY),
  )
}
