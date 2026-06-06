package arcanegolem.materialize.sample.android

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import arcanegolem.materialize.core.PdfDocumentSource
import arcanegolem.materialize.viewer.MaterializePdfViewer
import org.junit.Rule
import org.junit.Test

class MaterializePdfViewerErrorTest {
  @get:Rule
  val compose = createComposeRule()

  @Test
  fun missingFilePathShowsErrorContent() {
    compose.setContent {
      MaterializePdfViewer(
        source = PdfDocumentSource.FilePath(
          path = "/missing/materialize-test.pdf",
          identifier = "missing-file-path",
        ),
        modifier = Modifier.testTag("viewer"),
      )
    }

    compose.waitUntil(timeoutMillis = 5_000) {
      compose.onAllNodesWithText("PDF file path is not readable")
        .fetchSemanticsNodes()
        .isNotEmpty()
    }

    compose.onNodeWithText("PDF file path is not readable").assertIsDisplayed()
  }
}
