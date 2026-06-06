# Compose Viewers

`materialize-compose` provides a common entry point and Android Compose viewer primitives.

## Common Entry Point

`MaterializePdfViewer` accepts a portable `PdfDocumentSource` from common code.

```kotlin
MaterializePdfViewer(
  source = PdfDocumentSource.Bytes(bytes, identifier = "attachment-42"),
  modifier = Modifier.fillMaxSize(),
)
```

Supported shared sources:

| Source | Notes |
| --- | --- |
| `PdfDocumentSource.Bytes` | Portable and useful for encrypted app storage or already-downloaded files. |
| `PdfDocumentSource.Url` | Portable remote source with optional headers. |
| `PdfDocumentSource.FilePath` | Platform-readable path; prefer Android content URIs at app boundaries. |

On Android, the common viewer opens the document through `materialize-android` and renders with the lazy-column viewer. On iOS, it embeds PDFKit through Compose UIKit interop.

If your app uses FileKit for picking documents, keep the picked value in your app state and convert it at the platform boundary. Use `materialize-filekit` for Android `PdfProvider` conversion when opening a headless session.

## Android Lazy Column Viewer

Use `PdfLazyColumnViewer` when you already opened a `PdfDocumentSession<Bitmap>` and want a tiled continuous reader.

```kotlin
PdfLazyColumnViewer(
  document = document,
  modifier = Modifier.fillMaxSize(),
  config = PdfLazyViewerConfig(
    maxZoom = 6f,
    tileSizeSourcePx = 512,
    pageColorMode = PdfPageColorMode.Normal,
  ),
  statusContent = { metrics, error, reset ->
    ViewerToolbar(
      pageCount = metrics.pageCount,
      zoom = metrics.zoom,
      error = error,
      onReset = reset,
    )
  },
)
```

Use this viewer for long documents and high zoom. It renders low-resolution full pages first, then high-resolution tiles when zoom reaches `tileActivationRenderScale`.

## Android Pager Viewers

Use pager viewers for page-by-page readers.

```kotlin
PdfHorizontalPagerViewer(
  document = document,
  modifier = Modifier.fillMaxSize(),
  config = PdfPagerViewerConfig(maxZoom = 5f),
)
```

```kotlin
PdfVerticalPagerViewer(
  document = document,
  modifier = Modifier.fillMaxSize(),
)
```

Pager viewers render full pages for the current page and neighboring pages. They are simpler than the tiled lazy viewer, but less suitable for very high zoom on very large pages.

## Night Mode

All predefined Compose viewers accept `PdfPageColorMode`.

```kotlin
PdfLazyViewerConfig(
  pageColorMode = PdfPageColorMode.Night,
)
```

Use `Normal` for default page colors and `Night` when your reader should invert page rendering on a dark background.

## Material Dependency Boundary

Headless modules do not require Material UI. `materialize-compose` includes Material defaults for status/loading/error slots, but consumers can replace slots and build their own chrome.
