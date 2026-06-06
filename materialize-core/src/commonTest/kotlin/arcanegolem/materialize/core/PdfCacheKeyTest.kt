package arcanegolem.materialize.core

import kotlin.test.Test
import kotlin.test.assertEquals

class PdfCacheKeyTest {
  @Test
  fun documentKeySanitizesUnsafeCharacters() {
    assertEquals("sample_multipage.pdf", PdfCacheKey.document("sample/multipage.pdf"))
  }

  @Test
  fun emptyIdentifierFallsBackToDocument() {
    assertEquals("document", PdfCacheKey.document(" / "))
  }

  @Test
  fun pageKeyUsesDelimiterToAvoidConcatenationCollisions() {
    assertEquals("doc1::page::23", PdfCacheKey.page("doc1", 23))
  }
}
