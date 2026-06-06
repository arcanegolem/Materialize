package arcanegolem.materialize.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MaterializeErrorPolicyTest {
  @Test
  fun networkAndServerErrorsAreRetryable() {
    assertTrue(MaterializeErrorPolicy.isRetryable(MaterializeError.Network("Network failed")))
    assertTrue(MaterializeErrorPolicy.isRetryable(MaterializeError.HttpStatus(503, "Unavailable")))
    assertTrue(MaterializeErrorPolicy.isRetryable(MaterializeError.HttpStatus(429, "Rate limited")))
  }

  @Test
  fun documentAndPermissionErrorsAreNotRetryable() {
    assertFalse(MaterializeErrorPolicy.isRetryable(MaterializeError.PermissionDenied("Denied")))
    assertFalse(MaterializeErrorPolicy.isRetryable(MaterializeError.UnsupportedDocument("Unsupported")))
    assertFalse(MaterializeErrorPolicy.isRetryable(MaterializeError.CorruptDocument("Corrupt")))
    assertFalse(MaterializeErrorPolicy.isRetryable(MaterializeError.Cancelled()))
  }

  @Test
  fun diagnosticCodesAreStable() {
    assertEquals("http_404", MaterializeErrorPolicy.diagnosticCode(MaterializeError.HttpStatus(404, "Missing")))
    assertEquals("permission_denied", MaterializeErrorPolicy.diagnosticCode(MaterializeError.PermissionDenied("Denied")))
    assertEquals("page_out_of_range", MaterializeErrorPolicy.diagnosticCode(MaterializeError.PageOutOfRange(10, 3)))
  }
}
