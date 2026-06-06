package arcanegolem.materialize.viewer

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import arcanegolem.materialize.core.MaterializeError
import arcanegolem.materialize.core.PdfCacheOptions
import arcanegolem.materialize.core.PdfDocumentSource

/**
 * Displays a PDF from shared Compose code using the current platform PDF surface.
 *
 * This is the common entry point consumers should prefer when building Compose Multiplatform UI. The
 * implementation is platform-specific:
 *
 * - Android opens [source] through `materialize-android` and renders with the tiled
 *   [PdfLazyColumnViewer] primitive.
 * - iOS embeds native PDFKit through Compose UIKit interop for shared KMP Compose consumers.
 *   Native Swift consumers should still prefer the Swift/PDFKit package under `ios/MaterializeKit`.
 *
 * Example:
 *
 * ```kotlin
 * @Composable
 * fun InvoiceScreen(invoiceUrl: String) {
 *   MaterializePdfViewer(
 *     source = PdfDocumentSource.Url(
 *       url = invoiceUrl,
 *       identifier = "invoice-42",
 *       headers = mapOf("Authorization" to "Bearer token"),
 *     ),
 *     modifier = Modifier.fillMaxSize(),
 *   )
 * }
 * ```
 *
 * Example with custom errors:
 *
 * ```kotlin
 * MaterializePdfViewer(
 *   source = PdfDocumentSource.Bytes(bytes, identifier = "local-document"),
 *   errorContent = { error, retry ->
 *     Column {
 *       Text(MaterializeErrorPolicy.diagnosticCode(error))
 *       if (MaterializeErrorPolicy.isRetryable(error)) {
 *         Button(onClick = retry) { Text("Retry") }
 *       }
 *     }
 *   },
 * )
 * ```
 *
 * @param source Shared PDF source. Use [PdfDocumentSource.Bytes] or [PdfDocumentSource.Url] for
 * portable shared code. [PdfDocumentSource.FilePath] is platform-specific and depends on each actual
 * implementation.
 * @param modifier Compose modifier applied to the viewer root.
 * @param lazyConfig Android lazy-viewer tuning. iOS uses PDFKit's native zoom/render behavior and
 * ignores Android-specific tile/cache knobs.
 * @param cacheOptions Optional persistent document cache behavior. Use `null` for platform defaults,
 * [PdfCacheOptions.Disabled] to opt out, or pass a custom store to control cache location/method.
 * @param errorContent UI shown when opening fails. The `retry` lambda retries the open/load flow.
 */
@Composable
expect fun MaterializePdfViewer(
  source: PdfDocumentSource,
  modifier: Modifier = Modifier,
  lazyConfig: PdfLazyViewerConfig = PdfLazyViewerConfig(),
  cacheOptions: PdfCacheOptions? = null,
  errorContent: @Composable (error: MaterializeError, retry: () -> Unit) -> Unit = { error, _ ->
    MaterializeDefaultPdfErrorContent(error = error)
  },
)

/**
 * Default error presentation used by [MaterializePdfViewer].
 *
 * @param error Failure to show to the user.
 */
@Composable
fun MaterializeDefaultPdfErrorContent(error: MaterializeError) {
  Column {
    Text(error.message)
  }
}
