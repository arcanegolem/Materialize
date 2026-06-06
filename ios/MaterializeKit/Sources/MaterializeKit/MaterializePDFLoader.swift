import Foundation
import PDFKit

/// Loads platform-native `PDFDocument` instances from `MaterializePDFSource` values.
///
/// The loader maps expected failures into `MaterializePDFError`, preserves remote headers, validates
/// HTTP status codes, and starts security-scoped access for file URLs.
public struct MaterializePDFLoader: Sendable {
  private let session: URLSession

  /// Creates a loader.
  ///
  /// - Parameter session: URL session used for remote PDF downloads.
  public init(session: URLSession = .shared) {
    self.session = session
  }

  /// Loads a PDFKit document from a source.
  ///
  /// - Parameter source: PDF source to open.
  /// - Returns: Open PDFKit document.
  /// - Throws: `MaterializePDFError` for expected source, network, permission, and document errors.
  public func load(_ source: MaterializePDFSource) async throws -> PDFDocument {
    switch source {
    case let .data(data, _):
      return try makeDocument(data: data)

    case let .fileURL(url, _):
      let accessGranted = url.startAccessingSecurityScopedResource()
      defer {
        if accessGranted {
          url.stopAccessingSecurityScopedResource()
        }
      }

      guard FileManager.default.isReadableFile(atPath: url.path) else {
        throw MaterializePDFError.permissionDenied("PDF file is not readable")
      }

      guard let document = PDFDocument(url: url) else {
        throw MaterializePDFError.unsupportedDocument("Unable to open PDF document")
      }

      return document

    case let .remoteURL(url, _, headers):
      var request = URLRequest(url: url)
      headers.forEach { name, value in
        request.setValue(value, forHTTPHeaderField: name)
      }

      do {
        let (data, response) = try await session.data(for: request)
        if Task.isCancelled {
          throw MaterializePDFError.cancelled
        }

        if let httpResponse = response as? HTTPURLResponse,
           !(200...299).contains(httpResponse.statusCode) {
          throw MaterializePDFError.invalidHTTPStatus(httpResponse.statusCode)
        }

        guard !data.isEmpty else {
          throw MaterializePDFError.sourceUnavailable("Downloaded PDF data is empty")
        }

        return try makeDocument(data: data)
      } catch is CancellationError {
        throw MaterializePDFError.cancelled
      } catch let error as MaterializePDFError {
        throw error
      } catch {
        throw MaterializePDFError.network("Unable to download PDF")
      }
    }
  }

  /// Loads a headless Materialize document session.
  ///
  /// Use this when building a custom renderer that needs page metadata, full-page renders, or tile
  /// renders without using the ready-made SwiftUI viewer.
  public func loadSession(_ source: MaterializePDFSource) async throws -> MaterializePDFDocumentSession {
    MaterializePDFDocumentSession(
      document: try await load(source),
      identifier: source.identifier
    )
  }

  private func makeDocument(data: Data) throws -> PDFDocument {
    guard !data.isEmpty else {
      throw MaterializePDFError.sourceUnavailable("PDF data is empty")
    }

    guard let document = PDFDocument(data: data) else {
      throw MaterializePDFError.unsupportedDocument("Unable to open PDF document")
    }

    return document
  }
}
