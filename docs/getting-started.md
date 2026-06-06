# Getting Started

## Dependencies

Use only the modules your app needs:

```kotlin
dependencies {
  implementation("io.github.arcanegolem:materialize-core:<version>")
  implementation("io.github.arcanegolem:materialize-android:<version>")
  implementation("io.github.arcanegolem:materialize-compose:<version>")
  implementation("io.github.arcanegolem:materialize-filekit:<version>")
}
```

## Android Permissions

Remote URLs require internet permission:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Only enable cleartext traffic when your app intentionally loads `http://` URLs:

```xml
<application
  android:usesCleartextTraffic="true">
  ...
</application>
```

## First Common Compose Viewer

Use `MaterializePdfViewer` from shared Compose code:

```kotlin
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import arcanegolem.materialize.core.PdfDocumentSource
import arcanegolem.materialize.viewer.MaterializePdfViewer

@Composable
fun PdfScreen(url: String) {
  MaterializePdfViewer(
    source = PdfDocumentSource.Url(
      url = url,
      identifier = "remote-pdf",
    ),
    modifier = Modifier.fillMaxSize(),
  )
}
```

Use a stable `identifier` for the exact document contents. Change the identifier when the document changes so caches and viewer state do not reuse stale pages.

## Error Handling

Materialize reports typed failures through `MaterializeError`.

```kotlin
MaterializePdfViewer(
  source = source,
  errorContent = { error, retry ->
    PdfErrorPanel(
      message = error.message,
      canRetry = MaterializeErrorPolicy.isRetryable(error),
      onRetry = retry,
    )
  },
)
```

Prefer `MaterializeErrorPolicy.diagnosticCode(error)` for logs and analytics instead of parsing messages.
