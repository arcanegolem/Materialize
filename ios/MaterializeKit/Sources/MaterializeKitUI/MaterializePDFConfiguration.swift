import Foundation

/// Display and chrome configuration for the native SwiftUI PDF viewer.
public struct MaterializePDFConfiguration: Equatable, Sendable {
  /// PDFKit page display mode.
  public enum DisplayMode: Equatable, Sendable {
    case singlePage
    case singlePageContinuous
    case twoUp
    case twoUpContinuous
  }

  /// PDFKit page flow direction.
  public enum PageDirection: Equatable, Sendable {
    case vertical
    case horizontal
  }

  /// Optional viewer chrome treatment.
  public enum ChromeStyle: Equatable, Sendable {
    case system
    case liquidGlass
  }

  /// Page display mode.
  public var displayMode: DisplayMode

  /// Page flow direction.
  public var pageDirection: PageDirection

  /// Whether PDFKit should automatically fit pages to the view.
  public var autoScales: Bool

  /// Initial zero-based page index.
  public var initialPageIndex: Int

  /// Optional native chrome style.
  public var chromeStyle: ChromeStyle

  /// Creates a PDF viewer configuration.
  public init(
    displayMode: DisplayMode = .singlePageContinuous,
    pageDirection: PageDirection = .vertical,
    autoScales: Bool = true,
    initialPageIndex: Int = 0,
    chromeStyle: ChromeStyle = .system
  ) {
    self.displayMode = displayMode
    self.pageDirection = pageDirection
    self.autoScales = autoScales
    self.initialPageIndex = max(0, initialPageIndex)
    self.chromeStyle = chromeStyle
  }
}
