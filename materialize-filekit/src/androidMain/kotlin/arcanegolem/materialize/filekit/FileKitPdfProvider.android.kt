package arcanegolem.materialize.filekit

import arcanegolem.materialize.providers.PdfProvider
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.PlatformFile

/**
 * Converts a FileKit PDF source into the Android backend source model.
 *
 * Use this from Android/KMP UI code after a FileKit picker returns a [PlatformFile]. The adapter
 * preserves Android `content://` URIs when FileKit has one, so Storage Access Framework documents do
 * not need to be coerced into filesystem paths.
 *
 * Example:
 *
 * ```kotlin
 * val file: PlatformFile = pickerResult
 * val provider = file.asAndroidPdfProvider(identifier = "picked-pdf")
 * val opened = AndroidPdfDocumentInteractor(context).open(provider)
 * ```
 *
 * @param bitmapScale Legacy default render scale used by ready-made Android viewers.
 */
fun FileKitPdfSource.toAndroidPdfProvider(
  bitmapScale: Int = 1,
): PdfProvider {
  return file.asAndroidPdfProvider(
    identifier = identifier,
    bitmapScale = bitmapScale,
  )
}

/**
 * Converts a FileKit [PlatformFile] into an Android [PdfProvider].
 *
 * @param identifier Stable document identity used for renderer caches and state keys.
 * @param bitmapScale Legacy default render scale used by ready-made Android viewers.
 */
fun PlatformFile.asAndroidPdfProvider(
  identifier: String,
  bitmapScale: Int = 1,
): PdfProvider {
  return when (val androidFile = androidFile) {
    is AndroidFile.FileWrapper -> PdfProvider.FilePathProvider(
      path = androidFile.file.absolutePath,
      bitmapScale = bitmapScale,
      identifier = identifier,
    )
    is AndroidFile.UriWrapper -> PdfProvider.UriProvider(
      uri = androidFile.uri,
      bitmapScale = bitmapScale,
      identifier = identifier,
    )
  }
}
