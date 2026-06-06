import Foundation

public enum MaterializePDFError: Error, Equatable, LocalizedError, Sendable {
  case sourceUnavailable(String)
  case permissionDenied(String)
  case network(String)
  case invalidHTTPStatus(Int)
  case cacheWriteFailed(String)
  case cacheReadFailed(String)
  case corruptDocument(String)
  case passwordProtectedDocument(String)
  case renderFailed(pageIndex: Int?, message: String)
  case pageOutOfRange(requestedPageIndex: Int, pageCount: Int)
  case unsupportedDocument(String)
  case cancelled
  case unknown(String)

  public var errorDescription: String? {
    switch self {
    case let .sourceUnavailable(message),
      let .permissionDenied(message),
      let .network(message),
      let .cacheWriteFailed(message),
      let .cacheReadFailed(message),
      let .corruptDocument(message),
      let .passwordProtectedDocument(message),
      let .renderFailed(_, message),
      let .unsupportedDocument(message),
      let .unknown(message):
      return message
    case let .invalidHTTPStatus(status):
      return "PDF request failed with HTTP \(status)"
    case let .pageOutOfRange(requestedPageIndex, pageCount):
      return "Requested page \(requestedPageIndex) is outside document range 0..<\(pageCount)"
    case .cancelled:
      return "Operation cancelled"
    }
  }
}

public enum MaterializePDFErrorPolicy {
  public static func isRetryable(_ error: MaterializePDFError) -> Bool {
    switch error {
    case .network,
      .sourceUnavailable,
      .cacheReadFailed,
      .cacheWriteFailed,
      .renderFailed:
      return true
    case let .invalidHTTPStatus(status):
      return status == 408 || status == 429 || (500...599).contains(status)
    case .cancelled,
      .corruptDocument,
      .pageOutOfRange,
      .passwordProtectedDocument,
      .permissionDenied,
      .unsupportedDocument:
      return false
    case .unknown:
      return true
    }
  }

  public static func diagnosticCode(_ error: MaterializePDFError) -> String {
    switch error {
    case .sourceUnavailable:
      return "source_unavailable"
    case .permissionDenied:
      return "permission_denied"
    case .network:
      return "network"
    case let .invalidHTTPStatus(status):
      return "http_\(status)"
    case .cacheWriteFailed:
      return "cache_write_failed"
    case .cacheReadFailed:
      return "cache_read_failed"
    case .corruptDocument:
      return "corrupt_document"
    case .passwordProtectedDocument:
      return "password_protected_document"
    case .renderFailed:
      return "render_failed"
    case .pageOutOfRange:
      return "page_out_of_range"
    case .unsupportedDocument:
      return "unsupported_document"
    case .cancelled:
      return "cancelled"
    case .unknown:
      return "unknown"
    }
  }
}
