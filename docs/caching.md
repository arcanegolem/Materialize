# Caching

Materialize separates document caching from rendering. Consumers can disable caching, use the built-in stores, or provide a custom `PdfCacheStore`.

## Disable Caching

```kotlin
MaterializePdfViewer(
  source = source,
  cacheOptions = PdfCacheOptions.Disabled,
)
```

## Android Filesystem Cache

```kotlin
val cacheStore = AndroidPdfCacheStore(
  context = context,
  directory = File(context.cacheDir, "pdfs"),
  fileNameForIdentifier = { identifier -> "$identifier.pdf" },
)

val interactor = AndroidPdfDocumentInteractor(
  context = context,
  cacheOptions = PdfCacheOptions(store = cacheStore),
)
```

The Android store writes through a temporary file and then renames it into place.

## Common In-Memory Cache

```kotlin
val cacheOptions = PdfCacheOptions(
  store = MemoryPdfCacheStore(),
)
```

Use this for previews, tests, and short-lived sessions. It is not persistent across process death.

## Custom Store

Implement `PdfCacheStore` when your app must use a database, encrypted storage, scoped storage, or a pre-existing download cache.

```kotlin
class AppPdfCacheStore : PdfCacheStore {
  override suspend fun read(identifier: String): PdfCacheReadResult {
    val bytes = readBytesOrNull(identifier) ?: return PdfCacheReadResult.Miss
    return PdfCacheReadResult.Bytes(bytes, identifier)
  }

  override suspend fun write(
    identifier: String,
    bytes: ByteArray,
  ): PdfCacheWriteResult {
    saveBytes(identifier, bytes)
    return PdfCacheWriteResult.Success()
  }
}
```

Return `PdfCacheReadResult.CachedPath` when the platform can open a cached file path directly.

## Strict Cache Mode

By default, cache failures are non-fatal. A failed read falls back to the source, and a failed write still opens the fresh document.

Use strict flags only when cache integrity is part of your product behavior:

```kotlin
PdfCacheOptions(
  store = cacheStore,
  failOnReadError = true,
  failOnWriteError = true,
)
```
