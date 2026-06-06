# Android Headless API

Use `materialize-android` when you want to open and render PDFs programmatically without bundled UI.

## Open A Document

```kotlin
val interactor = AndroidPdfDocumentInteractor(context)

val opened = interactor.open(
  PdfProvider.UriProvider(
    uri = contentUri,
    bitmapScale = 1,
    identifier = "picked-document",
  )
)

when (opened) {
  is PdfOpenResult.Success -> {
    val document = opened.document
    try {
      // Render or inspect pages.
    } finally {
      document.close()
    }
  }
  is PdfOpenResult.Failure -> {
    handleError(opened.error)
  }
}
```

Always close `PdfDocumentSession` when the session is no longer needed. The Android implementation makes repeated `close()` calls safe and returns typed failures for render calls after close.

## Android Sources

| Provider | Use when |
| --- | --- |
| `BytesProvider` | You already have complete PDF bytes. |
| `UriProvider` | You received a Storage Access Framework or FileProvider `Uri`. Preferred for user-picked Android files. |
| `FilePathProvider` | You own a readable app-local path. |
| `UrlProvider` | You want the Android backend to download and optionally cache a remote PDF. |
| `ResProvider` | You bundle a PDF in `res/raw`. |

## Page Metadata

```kotlin
val pageInfo = document.pageInfo(0)
val pageCount = document.pageCount
```

Page indexes are zero-based.

## Render A Full Page

```kotlin
val result = document.renderPage(
  PdfPageRenderRequest(pageIndex = 0, scale = 2)
)

when (result) {
  is PdfRenderResult.Success -> imageView.setImageBitmap(result.image)
  is PdfRenderResult.Failure -> handleError(result.error)
}
```

## Render A Tile

Render tiles for custom zoomed UI instead of rendering a huge full-page bitmap.

```kotlin
val page = document.pageInfo(0) ?: return
val sourceRect = PdfPageRect(
  left = page.widthPx * 0.25f,
  top = page.heightPx * 0.25f,
  right = page.widthPx * 0.75f,
  bottom = page.heightPx * 0.75f,
)

val tile = document.renderTile(
  PdfPageTileRequest(
    pageIndex = 0,
    sourceRect = sourceRect,
    outputWidthPx = 1200,
    outputHeightPx = 1600,
  )
)
```

`renderTile` validates page range, rectangle size, and output size. Failures are returned as `PdfRenderResult.Failure`.
