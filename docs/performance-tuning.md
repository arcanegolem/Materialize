# Performance Tuning

Use the ready-made viewers first, then tune only when a document or device profile proves it is needed.

## Lazy Viewer Defaults

Start with conservative lazy-viewer settings:

```kotlin
PdfLazyViewerConfig(
  maxZoom = 6f,
  maxRenderScale = 4,
  fullPageMaxRenderScale = 2,
  tileActivationRenderScale = 3,
  tileSizeSourcePx = 512,
  pageCacheMaxPixels = 24_000_000,
  tileCacheMaxPixels = 48_000_000,
)
```

Important knobs:

| Option | Effect |
| --- | --- |
| `maxZoom` | Maximum interactive zoom. |
| `maxRenderScale` | Highest render-scale bucket. |
| `fullPageMaxRenderScale` | Highest scale for full-page bitmaps before tiles take over. |
| `tileActivationRenderScale` | Scale where high-resolution tiles begin rendering. |
| `tileSizeSourcePx` | Source-space tile size. |
| `tilePrefetchViewportCount` | Extra viewport heights to pre-render. |
| `pageCacheMaxPixels` | Full-page bitmap budget. |
| `tileCacheMaxPixels` | Tile bitmap budget. |

## Memory Rules

- Do not render every page at high zoom.
- Prefer full-page bitmaps at low zoom and visible source tiles at high zoom.
- Bound cache size by pixel count, not item count.
- Cancel stale render jobs when viewport, zoom, or document changes.
- Release images when cache entries are evicted.
- Trim tile caches aggressively on Android memory-pressure callbacks.

## Tiling Rules

- Quantize zoom with `pdfLazyViewerRenderScale`.
- Render visible tiles before prefetch tiles.
- Keep `tileSizeSourcePx` near `512` unless profiling shows a better value.
- Increase `sourcePaddingScreenPx` only if tile edges become visible while panning.
- Lower `tileCacheMaxPixels` for low-memory devices.

## Benchmarking

Emulator benchmark smoke is useful for functional validation only. Use release builds on physical devices before making performance claims or setting thresholds.

Measure:

- first page render,
- long-document scroll,
- high-zoom pan,
- repeated pinch,
- cache-hit reopen,
- low-memory behavior.
