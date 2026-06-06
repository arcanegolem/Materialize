package arcanegolem.materialize.sample.kmp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import arcanegolem.materialize.core.PdfDocumentSource

@Composable
actual fun rememberPlatformSamplePdfSource(): PdfDocumentSource? = remember {
  PdfDocumentSource.Url(
    url = "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf",
    identifier = "ios-common-dummy-pdf",
  )
}
