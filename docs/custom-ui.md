# Custom UI Primitives

Materialize is designed so consumers can build custom PDF UI without depending on bundled controls.

Use the headless `PdfDocumentSession` for rendering and the Compose model helpers for viewport math.

## Recommended Architecture

1. Open a `PdfDocumentSession` in platform code.
2. Keep page metadata in UI state.
3. Fit each page to the viewport at `zoom = 1f`.
4. Track pinch zoom and pan.
5. Render full-page bitmaps for continuity.
6. Render source tiles only for visible high-zoom regions.
7. Bound bitmap memory with an LRU/pixel budget.
8. Cancel stale renders when zoom, page, or viewport changes.

## Render Scale Buckets

```kotlin
val renderScale = pdfLazyViewerRenderScale(
  zoom = zoom,
  maxRenderScale = 4,
)
```

Use integer buckets to avoid re-rendering on every tiny zoom delta.

## Visible Tile Requests

```kotlin
val visibleRequests = buildVisiblePdfTileRequestsForViewport(
  pageInfo = pageInfo,
  itemOffsetPx = itemOffsetPx,
  itemSizePx = itemSizePx,
  viewportStartOffsetPx = viewportStart,
  viewportEndOffsetPx = viewportEnd,
  viewportWidthPx = viewportWidth,
  zoom = zoom,
  horizontalOffsetPx = horizontalOffset,
  renderScale = renderScale,
  tileSizeSourcePx = 512,
  sourcePaddingScreenPx = 96f,
)
```

Add prefetching by calling the same function with `prefetchViewportCount`.

```kotlin
val queue = prioritizePdfTileRequests(
  visibleRequests = visibleRequests,
  prefetchedRequests = prefetchedRequests,
)
```

Render visible requests before prefetch requests.

## Cache Keys And Budgeting

```kotlin
val tileCache = PdfPixelBudgetCache<PdfRenderedTileKey>(
  maxPixels = 48_000_000,
)

val key = request.toPdfRenderedTileKey(renderScale)
if (!tileCache.contains(key)) {
  val result = document.renderTile(request)
  // Store bitmap and account for pixels.
}
```

The cache model stores accounting only. Your UI owns platform images and removes them in the eviction callback.

## Pinch Math

Use the provided helpers if your layout is a lazy column fitted to viewport width:

```kotlin
val nextHorizontalOffset = calculatePdfZoomedHorizontalOffset(
  viewportWidthPx = viewportWidth,
  centroidX = centroid.x,
  previousZoom = zoom,
  nextZoom = nextZoom,
  previousOffsetPx = horizontalOffset,
  panX = pan.x,
)

val scrollDelta = calculatePdfZoomScrollDelta(
  firstVisibleItemScrollOffsetPx = firstVisibleOffset,
  centroidY = centroid.y,
  previousZoom = zoom,
  nextZoom = nextZoom,
  panY = pan.y,
)
```

When two or more pointers are active, consume pointer changes before the lazy list scrolls. This prevents vertical pinch gestures from being interpreted as normal list scroll.

## Experimental API Marker

Low-level renderer scheduling helpers are annotated with `MaterializeExperimentalApi`. Use them from a small adapter layer in your app so future library changes are easy to absorb.
