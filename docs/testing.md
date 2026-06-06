# Testing

Test the behavior your app depends on: opening sources, cache decisions, render lifecycle, error handling, and gestures in your own UI.

## Source And Error Tests

Cover each source type you expose to users:

- valid local file, byte array, URL, and Android URI inputs
- missing file or revoked URI permission
- failed network request, bad status code, and invalid PDF bytes
- user-visible error mapping through `MaterializeErrorPolicy`
- retry behavior after replacing a failed source

Keep error assertions at the library boundary. Your app should not need to inspect platform exceptions directly.

```kotlin
val error = MaterializeError.OpenFailed("Cannot open document", cause)
val userMessage = errorPolicy.messageFor(error)
```

## Cache Tests

If you use `PdfCacheStore`, test cache policy separately from rendering:

- first open stores bytes under the expected key
- second open reads from cache without downloading again
- failed downloads do not poison the cache
- stale or deleted entries fall back to the source
- cache clear removes only entries owned by your app or namespace

For deterministic tests, provide a fake `PdfCacheStore` from your app and assert calls made by the integration layer.

## Android Rendering Tests

For Android apps, add instrumentation around the headless renderer:

- open a small sample PDF from app assets or test resources
- read page metadata through `PdfDocumentSession.pageInfo`
- render a full page at a bounded size
- render a tile at high zoom
- close the session and verify later calls are treated as lifecycle errors
- cancel an in-flight render when the UI leaves the screen

Use small PDFs for correctness tests. Use separate performance tests for large documents.

## Compose UI Tests

When using `materialize-compose`, test your UI contract rather than internal tile implementation:

- loading state appears before the first page
- error slot appears for invalid sources
- night mode can be toggled without reopening the screen
- two-finger gestures zoom the document without triggering accidental one-finger scroll behavior
- page controls and custom chrome stay synchronized with viewer state

For custom readers, keep gesture math in a small state holder so it can be unit-tested without Compose.

## iOS Validation

Run iOS validation on macOS in the app that consumes the library:

- compile shared KMP sources for the iOS target you ship
- open the common Compose viewer if your app uses Compose Multiplatform
- open the native Swift/PDFKit implementation if your app uses SwiftUI
- validate file picker, URL, and cached-file flows
- verify pinch, pan, dark appearance, and document lifecycle on simulator and at least one physical device before release

Windows development can keep these tests in the repository, but execution should happen on macOS or CI with macOS runners.

## Performance Validation

Use release builds when evaluating large PDFs. Validate:

- initial page appears quickly at `baseRenderScale`
- high-zoom tiles replace low-resolution previews without distortion
- memory remains bounded while scrolling through long documents
- repeated zoom and pan gestures do not grow cache usage indefinitely
- document close and source changes cancel pending work

Performance numbers from emulators are useful for smoke checks only. Use physical devices before making product decisions.
