import CoreGraphics
import Foundation
import PDFKit

/// Metadata for a PDF page in PDF page units.
public struct MaterializePDFPageInfo: Equatable, Sendable {
  /// Zero-based page index.
  public let pageIndex: Int

  /// Page width in PDF page units.
  public let width: CGFloat

  /// Page height in PDF page units.
  public let height: CGFloat

  public init(pageIndex: Int, width: CGFloat, height: CGFloat) {
    self.pageIndex = pageIndex
    self.width = width
    self.height = height
  }
}

/// Full-page render request.
public struct MaterializePDFPageRenderRequest: Equatable, Sendable {
  /// Zero-based page index.
  public let pageIndex: Int

  /// Integer output scale. Values below `1` are coerced to `1`.
  public let scale: Int

  public init(pageIndex: Int, scale: Int = 1) {
    self.pageIndex = pageIndex
    self.scale = max(1, scale)
  }
}

/// Rectangle in PDF page coordinate space using a shared top-left origin.
public struct MaterializePDFPageRect: Equatable, Sendable {
  public let left: CGFloat
  public let top: CGFloat
  public let right: CGFloat
  public let bottom: CGFloat

  public var width: CGFloat {
    right - left
  }

  public var height: CGFloat {
    bottom - top
  }

  public init(left: CGFloat, top: CGFloat, right: CGFloat, bottom: CGFloat) {
    self.left = left
    self.top = top
    self.right = right
    self.bottom = bottom
  }

  public func isValid() -> Bool {
    width > 0 && height > 0
  }

  public func clamped(to pageInfo: MaterializePDFPageInfo) -> MaterializePDFPageRect {
    MaterializePDFPageRect(
      left: min(max(left, 0), pageInfo.width),
      top: min(max(top, 0), pageInfo.height),
      right: min(max(right, 0), pageInfo.width),
      bottom: min(max(bottom, 0), pageInfo.height)
    )
  }

  public static func fullPage(_ pageInfo: MaterializePDFPageInfo) -> MaterializePDFPageRect {
    MaterializePDFPageRect(
      left: 0,
      top: 0,
      right: pageInfo.width,
      bottom: pageInfo.height
    )
  }
}

/// Tile render request for a region of a PDF page.
public struct MaterializePDFTileRequest: Equatable, Sendable {
  public let pageIndex: Int
  public let sourceRect: MaterializePDFPageRect
  public let outputWidth: Int
  public let outputHeight: Int

  public init(
    pageIndex: Int,
    sourceRect: MaterializePDFPageRect,
    outputWidth: Int,
    outputHeight: Int
  ) {
    self.pageIndex = pageIndex
    self.sourceRect = sourceRect
    self.outputWidth = outputWidth
    self.outputHeight = outputHeight
  }

  public func isValid() -> Bool {
    sourceRect.isValid() && outputWidth > 0 && outputHeight > 0
  }
}

/// Helpers for building common tile requests.
public enum MaterializePDFTileGrid {
  public static func fullPageRequest(
    pageInfo: MaterializePDFPageInfo,
    scale: Int
  ) -> MaterializePDFTileRequest {
    let safeScale = max(1, scale)
    return MaterializePDFTileRequest(
      pageIndex: pageInfo.pageIndex,
      sourceRect: .fullPage(pageInfo),
      outputWidth: max(1, Int(pageInfo.width.rounded()) * safeScale),
      outputHeight: max(1, Int(pageInfo.height.rounded()) * safeScale)
    )
  }

  public static func fixedSizeTiles(
    pageInfo: MaterializePDFPageInfo,
    tileSize: Int,
    renderScale: CGFloat
  ) -> [MaterializePDFTileRequest] {
    let safeTileSize = max(1, tileSize)
    let safeRenderScale = max(0.1, renderScale)
    let tileWidthPageUnits = CGFloat(safeTileSize) / safeRenderScale
    let tileHeightPageUnits = CGFloat(safeTileSize) / safeRenderScale
    var requests: [MaterializePDFTileRequest] = []

    var top: CGFloat = 0
    while top < pageInfo.height {
      var left: CGFloat = 0
      let bottom = min(top + tileHeightPageUnits, pageInfo.height)

      while left < pageInfo.width {
        let right = min(left + tileWidthPageUnits, pageInfo.width)
        let rect = MaterializePDFPageRect(
          left: left,
          top: top,
          right: right,
          bottom: bottom
        )

        requests.append(
          MaterializePDFTileRequest(
            pageIndex: pageInfo.pageIndex,
            sourceRect: rect,
            outputWidth: max(1, Int((rect.width * safeRenderScale).rounded(.down))),
            outputHeight: max(1, Int((rect.height * safeRenderScale).rounded(.down)))
          )
        )

        left += tileWidthPageUnits
      }

      top += tileHeightPageUnits
    }

    return requests
  }
}

/// Rendered PDF page or tile image.
public struct MaterializePDFRenderedTile {
  public let image: CGImage
  public let pageInfo: MaterializePDFPageInfo

  public init(image: CGImage, pageInfo: MaterializePDFPageInfo) {
    self.image = image
    self.pageInfo = pageInfo
  }
}

/// Headless native iOS PDF document session.
///
/// Sessions own a PDFKit document and expose programmatic page metadata, full-page rendering, and
/// tile rendering. Always call `close()` when the owner screen or service is done with the session.
public final class MaterializePDFDocumentSession: @unchecked Sendable {
  /// Stable document identity propagated from `MaterializePDFSource`.
  public let identifier: String

  private let document: PDFDocument
  private let lock = NSLock()
  private let knownPageCount: Int
  private var closed = false
  private let maximumRenderPixels = 67_108_864

  public init(
    document: PDFDocument,
    identifier: String = "document"
  ) {
    self.identifier = identifier
    self.document = document
    self.knownPageCount = document.pageCount
  }

  public var pageCount: Int {
    lock.withLock {
      closed ? knownPageCount : document.pageCount
    }
  }

  /// Returns page metadata for a zero-based page index, or `nil` when unavailable.
  public func pageInfo(pageIndex: Int) -> MaterializePDFPageInfo? {
    lock.withLock {
      guard !closed,
            pageIndex >= 0,
            pageIndex < knownPageCount,
            let page = document.page(at: pageIndex) else {
        return nil
      }

      let bounds = page.bounds(for: .mediaBox)
      return MaterializePDFPageInfo(
        pageIndex: pageIndex,
        width: bounds.width,
        height: bounds.height
      )
    }
  }

  /// Renders an entire page.
  public func renderPage(_ request: MaterializePDFPageRenderRequest) throws -> MaterializePDFRenderedTile {
    guard let pageInfo = pageInfo(pageIndex: request.pageIndex) else {
      if isClosed {
        throw MaterializePDFError.sourceUnavailable("PDF document session is closed")
      }
      throw MaterializePDFError.pageOutOfRange(
        requestedPageIndex: request.pageIndex,
        pageCount: pageCount
      )
    }

    return try renderTile(
      MaterializePDFTileGrid.fullPageRequest(
        pageInfo: pageInfo,
        scale: request.scale
      )
    )
  }

  /// Renders a source rectangle into a bitmap tile.
  public func renderTile(_ request: MaterializePDFTileRequest) throws -> MaterializePDFRenderedTile {
    if isClosed {
      throw MaterializePDFError.sourceUnavailable("PDF document session is closed")
    }

    guard request.isValid() else {
      throw MaterializePDFError.renderFailed(
        pageIndex: request.pageIndex,
        message: "Invalid PDF tile render request"
      )
    }

    let requestedPixels = Int64(request.outputWidth) * Int64(request.outputHeight)
    if requestedPixels > maximumRenderPixels {
      throw MaterializePDFError.renderFailed(
        pageIndex: request.pageIndex,
        message: "PDF tile render request is too large"
      )
    }

    return try lock.withLock {
      if closed {
        throw MaterializePDFError.sourceUnavailable("PDF document session is closed")
      }

      guard request.pageIndex >= 0,
            request.pageIndex < knownPageCount,
            let page = document.page(at: request.pageIndex) else {
        throw MaterializePDFError.pageOutOfRange(
          requestedPageIndex: request.pageIndex,
          pageCount: knownPageCount
        )
      }

      let bounds = page.bounds(for: .mediaBox)
      let pageInfo = MaterializePDFPageInfo(
        pageIndex: request.pageIndex,
        width: bounds.width,
        height: bounds.height
      )
      let source = request.sourceRect.clamped(to: pageInfo)
      guard source.isValid() else {
        throw MaterializePDFError.renderFailed(
          pageIndex: request.pageIndex,
          message: "PDF tile source rectangle is outside the page"
        )
      }

      let colorSpace = CGColorSpaceCreateDeviceRGB()
      guard let context = CGContext(
        data: nil,
        width: request.outputWidth,
        height: request.outputHeight,
        bitsPerComponent: 8,
        bytesPerRow: 0,
        space: colorSpace,
        bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
      ) else {
        throw MaterializePDFError.renderFailed(
          pageIndex: request.pageIndex,
          message: "Unable to allocate tile bitmap"
        )
      }

      context.setFillColor(CGColor(red: 1, green: 1, blue: 1, alpha: 1))
      context.fill(CGRect(x: 0, y: 0, width: request.outputWidth, height: request.outputHeight))

      // Public rects use a top-left origin to match Android and shared viewport math.
      let pageHeight = pageInfo.height
      context.saveGState()
      context.translateBy(x: 0, y: CGFloat(request.outputHeight))
      context.scaleBy(
        x: CGFloat(request.outputWidth) / source.width,
        y: -CGFloat(request.outputHeight) / source.height
      )
      context.translateBy(x: -source.left, y: -(pageHeight - source.bottom))
      page.draw(with: .mediaBox, to: context)
      context.restoreGState()

      guard let image = context.makeImage() else {
        throw MaterializePDFError.renderFailed(
          pageIndex: request.pageIndex,
          message: "Unable to create rendered tile image"
        )
      }

      return MaterializePDFRenderedTile(
        image: image,
        pageInfo: MaterializePDFPageInfo(
          pageIndex: request.pageIndex,
          width: CGFloat(request.outputWidth),
          height: CGFloat(request.outputHeight)
        )
      )
    }
  }

  /// Marks the session closed. Repeated calls are safe.
  public func close() {
    lock.withLock {
      closed = true
    }
  }

  /// Whether the session has been closed.
  public var isClosed: Bool {
    lock.withLock {
      closed
    }
  }
}

private extension NSLock {
  func withLock<T>(_ block: () throws -> T) rethrows -> T {
    lock()
    defer { unlock() }
    return try block()
  }
}
