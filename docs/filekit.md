# FileKit

`materialize-filekit` is optional. Use it when your KMP app already uses FileKit for file picking.

## Common Source

```kotlin
val source = platformFile.asPdfDocumentSource(
  identifier = "picked-pdf",
)
```

This returns a `PdfDocumentSource`, which can be kept in shared state. Use portable `Bytes`, `Url`, or `FilePath` sources with the common `MaterializePdfViewer`. For Android headless rendering, convert FileKit results to `PdfProvider` before opening.

## Android Provider

When opening a FileKit result through the Android headless API, convert it to `PdfProvider`:

```kotlin
val provider = platformFile.asAndroidPdfProvider(
  identifier = "picked-pdf",
)

val opened = AndroidPdfDocumentInteractor(context).open(provider)
```

The Android adapter preserves FileKit `content://` URIs when available, which keeps Storage Access Framework behavior intact.

## Best Practices

- Do not coerce a user-selected `content://` URI into a filesystem path.
- Use a stable identifier based on your app state, not a temporary display name.
- Keep FileKit values at the app boundary and convert them before passing them into platform renderers.
- Keep FileKit as an optional boundary; apps that do not use FileKit can use `PdfDocumentSource` or `PdfProvider` directly.
