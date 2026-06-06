# Materialize ![Maven Central Version](https://img.shields.io/maven-central/v/io.github.arcanegolem/materialize)

![Materialize Header](https://github.com/arcanegolem/Materialize/blob/master/files/materialize_header.png)

PDF rendering and viewer primitives for Android, Kotlin Multiplatform mobile, and native iOS.

Start with [Getting Started](docs/getting-started.md). Use [Compose Viewers](docs/compose-viewers.md) for ready-made UI, [Android Headless API](docs/android-headless.md) for programmatic rendering, and [Custom UI Primitives](docs/custom-ui.md) for fully custom readers.

## Modules

- `materialize-core`: headless PDF contracts, render requests, tile math, errors, and cache helpers.
- `materialize-android`: Android `PdfRenderer` backend and Android source providers.
- `materialize-compose`: Compose Multiplatform entry point plus Android lazy/pager viewer primitives.
- `materialize-filekit`: optional FileKit adapters.
- `ios/MaterializeKit`: native Swift/PDFKit implementation.

## Android Requirements

[OPTIONAL] Add `INTERNET` permission to your Android Manifest if you intend to retrieve PDF documents via URLs.

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

[OPTIONAL] Set `android:usesCleartextTraffic="true"` in your Android Manifest `<application>` tag to enable downloading PDF documents from insecure `http://` URLs.

```xml
<application android:usesCleartextTraffic="true">
  ...
</application>
```

## Dependencies

Add only the modules your app needs:

```gradle
dependencies {
  implementation("io.github.arcanegolem:materialize-core:<version>")
  implementation("io.github.arcanegolem:materialize-android:<version>")
  implementation("io.github.arcanegolem:materialize-compose:<version>")
  implementation("io.github.arcanegolem:materialize-filekit:<version>")
}
```

## Example Usage

Use the common Compose entry point from shared KMP UI:

```kotlin
MaterializePdfViewer(
  source = PdfDocumentSource.Url(
    url = "https://example.com/document.pdf",
    identifier = "remote-document",
  ),
  cacheOptions = PdfCacheOptions.Disabled,
  modifier = Modifier.fillMaxSize(),
)
```

Use the Android lazy viewer when you already own an open headless session:

```kotlin
PdfLazyColumnViewer(
  document = document,
  modifier = Modifier.fillMaxSize(),
  config = PdfLazyViewerConfig(
    maxZoom = 6f,
    pageColorMode = PdfPageColorMode.Night,
  ),
)
```

Use pager primitives for page-by-page readers:

```kotlin
PdfHorizontalPagerViewer(
  document = document,
  modifier = Modifier.fillMaxSize(),
)
```

Use `MaterializePdfViewer` for a common ready-made viewer, or open a `PdfDocumentSession` and compose `PdfLazyColumnViewer`, `PdfHorizontalPagerViewer`, or `PdfVerticalPagerViewer` for custom UI.
