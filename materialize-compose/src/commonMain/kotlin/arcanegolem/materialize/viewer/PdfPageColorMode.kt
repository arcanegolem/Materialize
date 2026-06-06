package arcanegolem.materialize.viewer

/**
 * Predefined page color treatments for ready-made PDF viewers.
 *
 * `Night` is intended for low-light reading. It darkens the viewer chrome and applies a predefined
 * inverted page color treatment to rendered page bitmaps.
 */
enum class PdfPageColorMode {
  /**
   * Render PDF pages with their original colors on a light viewer background.
   */
  Normal,

  /**
   * Render PDF pages with a dark viewer background and inverted page bitmap colors.
   */
  Night,
}
