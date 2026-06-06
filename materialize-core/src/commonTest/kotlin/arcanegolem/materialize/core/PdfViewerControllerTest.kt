package arcanegolem.materialize.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PdfViewerControllerTest {
  private val controller = PdfViewerController()

  @Test
  fun parsePageInputUsesOneBasedUserInput() {
    assertEquals(0, controller.parsePageInput("1", pageCount = 10))
    assertEquals(4, controller.parsePageInput("5", pageCount = 10))
  }

  @Test
  fun parsePageInputClampsToLastPage() {
    assertEquals(9, controller.parsePageInput("50", pageCount = 10))
  }

  @Test
  fun parsePageInputReturnsNullForInvalidText() {
    assertNull(controller.parsePageInput("abc", pageCount = 10))
  }
}
