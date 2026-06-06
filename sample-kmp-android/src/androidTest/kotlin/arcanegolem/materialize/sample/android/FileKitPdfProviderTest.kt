package arcanegolem.materialize.sample.android

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import arcanegolem.materialize.filekit.asAndroidPdfProvider
import arcanegolem.materialize.providers.PdfProvider
import io.github.vinceglb.filekit.PlatformFile
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileKitPdfProviderTest {
  @Test
  fun fileKitFileMapsToAndroidProvider() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val file = File(context.cacheDir, "filekit-file.pdf")
    val provider = PlatformFile(file).asAndroidPdfProvider(identifier = "filekit-file-test")

    assertTrue(provider is PdfProvider.FilePathProvider)
    assertEquals(file.absolutePath, (provider as PdfProvider.FilePathProvider).path)
  }

  @Test
  fun fileKitUriMapsToAndroidProvider() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val uri = Uri.parse("content://${context.packageName}.fileprovider/cache/sample.pdf")
    val provider = PlatformFile(uri).asAndroidPdfProvider(identifier = "filekit-uri-test")

    assertTrue(provider is PdfProvider.UriProvider)
    assertEquals(uri, (provider as PdfProvider.UriProvider).uri)
  }
}
