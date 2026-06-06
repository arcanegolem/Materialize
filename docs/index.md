# Materialize

Materialize is a PDF loading, rendering, caching, and viewer toolkit for Android and Kotlin Multiplatform mobile apps.

It is split into small modules so apps can choose the level they need:

| Module | Use when |
| --- | --- |
| `materialize-core` | You need shared source models, typed errors, cache contracts, render requests, and tile math. |
| `materialize-android` | You need Android `PdfRenderer` access without bundled UI. |
| `materialize-compose` | You need Compose Multiplatform entry points or Android Compose viewer primitives. |
| `materialize-filekit` | You use FileKit for multiplatform file picking. |
| `ios/MaterializeKit` | You want a native SwiftUI/PDFKit implementation on iOS. |

## Choose An Integration

- Use [Getting Started](getting-started.md) for dependencies, permissions, and the first viewer.
- Use [Compose Viewers](compose-viewers.md) for ready-made common Compose, lazy-column, and pager viewers.
- Use [Android Headless API](android-headless.md) when you want to render PDF pages programmatically.
- Use [Custom UI Primitives](custom-ui.md) when you want your own PDF reader UI.
- Use [Caching](caching.md) to control where documents are stored.
- Use [FileKit](filekit.md) for user-selected files in KMP apps.
- Use [iOS](ios.md) for Compose iOS and native SwiftUI/PDFKit integration notes.
- Use [Performance Tuning](performance-tuning.md) and [Testing](testing.md) before shipping.
