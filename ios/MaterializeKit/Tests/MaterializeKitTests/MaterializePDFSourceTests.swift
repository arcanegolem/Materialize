import Foundation
import PDFKit
import Testing
@testable import MaterializeKit
@testable import MaterializeKitUI

struct MaterializePDFSourceTests {
  @Test
  func exposesStableIdentifier() {
    let source = MaterializePDFSource.remoteURL(
      URL(string: "https://example.com/sample.pdf")!,
      identifier: "sample",
      headers: ["Authorization": "Bearer token"]
    )

    #expect(source.identifier == "sample")
  }

  @Test
  func clampsNegativeInitialPage() {
    let configuration = MaterializePDFConfiguration(initialPageIndex: -10)

    #expect(configuration.initialPageIndex == 0)
  }

  @Test
  func tileGridBuildsFullPageRequest() {
    let pageInfo = MaterializePDFPageInfo(pageIndex: 1, width: 200, height: 300)

    let request = MaterializePDFTileGrid.fullPageRequest(pageInfo: pageInfo, scale: 2)

    #expect(request.pageIndex == 1)
    #expect(request.outputWidth == 400)
    #expect(request.outputHeight == 600)
    #expect(request.sourceRect == .fullPage(pageInfo))
  }

  @Test
  func tileGridBuildsFixedSizeTiles() {
    let pageInfo = MaterializePDFPageInfo(pageIndex: 0, width: 1000, height: 1000)

    let requests = MaterializePDFTileGrid.fixedSizeTiles(
      pageInfo: pageInfo,
      tileSize: 500,
      renderScale: 1
    )

    #expect(requests.count == 4)
    #expect(requests.allSatisfy { $0.pageIndex == 0 })
  }

  @Test
  func errorPolicyMatchesRetryableHttpErrors() {
    #expect(MaterializePDFErrorPolicy.isRetryable(.invalidHTTPStatus(503)))
    #expect(!MaterializePDFErrorPolicy.isRetryable(.invalidHTTPStatus(404)))
    #expect(MaterializePDFErrorPolicy.diagnosticCode(.invalidHTTPStatus(503)) == "http_503")
  }

  @Test
  func closedSessionReturnsSourceUnavailable() {
    let session = MaterializePDFDocumentSession(document: PDFDocument())

    session.close()

    #expect(session.isClosed)
    #expect(session.pageCount == 0)

    do {
      _ = try session.renderPage(MaterializePDFPageRenderRequest(pageIndex: 0))
      Issue.record("Expected renderPage to throw after close")
    } catch let error as MaterializePDFError {
      #expect(error == .sourceUnavailable("PDF document session is closed"))
    } catch {
      Issue.record("Expected MaterializePDFError after close")
    }
  }
}
