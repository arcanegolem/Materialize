import Foundation

/// Platform-native PDF source model for MaterializeKit.
///
/// Use this type in Swift and SwiftUI integrations. Shared KMP Compose code uses
/// `PdfDocumentSource` instead.
public enum MaterializePDFSource: Equatable, Sendable {
  /// Complete in-memory PDF file data.
  case data(Data, identifier: String)

  /// Local PDF file URL. Security-scoped access is handled by `MaterializePDFLoader`.
  case fileURL(URL, identifier: String)

  /// Remote PDF URL with optional request headers.
  case remoteURL(URL, identifier: String, headers: [String: String] = [:])

  /// Stable document identity used by caches, task keys, and diagnostics.
  public var identifier: String {
    switch self {
    case let .data(_, identifier),
      let .fileURL(_, identifier),
      let .remoteURL(_, identifier, _):
      return identifier
    }
  }
}
