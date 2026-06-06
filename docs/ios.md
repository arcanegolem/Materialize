# iOS

Materialize has two iOS integration paths.

## Compose Multiplatform iOS

Use the common `MaterializePdfViewer` from shared Compose UI. The iOS implementation uses PDFKit through UIKit interop.

```kotlin
MaterializePdfViewer(
  source = PdfDocumentSource.Url(
    url = "https://example.com/document.pdf",
    identifier = "remote-document",
  ),
  modifier = Modifier.fillMaxSize(),
)
```

`PdfLazyViewerConfig` is Android-specific. The iOS actual uses PDFKit zooming and rendering behavior.

## Native SwiftUI

Use `ios/MaterializeKit` when building native SwiftUI screens.

```swift
import MaterializeKit
import MaterializeKitUI

MaterializePDFViewer(
  source: .url(
    URL(string: "https://example.com/document.pdf")!,
    identifier: "remote-document"
  ),
  configuration: MaterializePDFConfiguration(
    displayMode: .singlePageContinuous,
    pageDirection: .vertical,
    autoScales: true
  )
)
```

Use `MaterializePDFLoader` and `MaterializePDFDocumentSession` when you need programmatic access to page metadata and rendered pages.

```swift
let session = try await MaterializePDFLoader().loadSession(source)
defer { session.close() }

let page = session.pageInfo(pageIndex: 0)
let rendered = try session.renderPage(.init(pageIndex: 0, scale: 2))
```

## iOS Validation

Run iOS compilation, Swift tests, and simulator UI validation on macOS before shipping an iOS integration.
