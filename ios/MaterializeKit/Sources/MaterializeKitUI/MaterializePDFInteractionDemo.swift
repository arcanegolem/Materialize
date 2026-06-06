import MaterializeKit
import SwiftUI
import UIKit

public struct MaterializePDFInteractionDemo: View {
  private let source: MaterializePDFSource
  private let loader: MaterializePDFLoader

  @State private var session: MaterializePDFDocumentSession?
  @State private var pageIndex = 0
  @State private var pageCount = 0
  @State private var pageInfo: MaterializePDFPageInfo?
  @State private var renderedImage: UIImage?
  @State private var status = "Open a PDF document to start."
  @State private var error: MaterializePDFError?
  @State private var tileCount = 0
  @State private var isBusy = false

  public init(
    source: MaterializePDFSource,
    loader: MaterializePDFLoader = .init()
  ) {
    self.source = source
    self.loader = loader
  }

  public var body: some View {
    VStack(spacing: 0) {
      controls
        .padding()
        .background(.regularMaterial)

      Group {
        if let renderedImage {
          Image(uiImage: renderedImage)
            .resizable()
            .scaledToFit()
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(.secondarySystemBackground))
        } else {
          Text(isBusy ? "Working..." : "No rendered output yet")
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(.secondarySystemBackground))
        }
      }

      diagnostics
        .padding()
        .background(.regularMaterial)
    }
    .task(id: source.identifier) {
      await open()
    }
    .onDisappear {
      close()
    }
  }

  private var controls: some View {
    VStack(alignment: .leading, spacing: 12) {
      Text("MaterializeKit PDF API Demo")
        .font(.headline)

      HStack {
        Button("Open") {
          Task { await open() }
        }
        .disabled(isBusy)

        Button("Close") {
          close()
        }
        .disabled(session == nil || isBusy)

        Spacer()

        Button("-") {
          selectPage(max(0, pageIndex - 1))
        }
        .disabled(session == nil || isBusy)

        Text("\(pageIndex + 1)/\(max(pageCount, 1))")
          .monospacedDigit()

        Button("+") {
          selectPage(min(max(pageCount - 1, 0), pageIndex + 1))
        }
        .disabled(session == nil || isBusy)
      }

      HStack {
        Button("Page info") {
          refreshPageInfo()
        }
        .disabled(session == nil || isBusy)

        Button("Render page") {
          Task { await renderPage() }
        }
        .disabled(session == nil || isBusy)

        Button("Render tile") {
          Task { await renderCenterTile() }
        }
        .disabled(session == nil || isBusy)

        Button("Tile grid") {
          generateTileGrid()
        }
        .disabled(session == nil || isBusy)
      }
    }
  }

  private var diagnostics: some View {
    VStack(alignment: .leading, spacing: 6) {
      Text(status)
      Text("Page info: \(pageInfo.map { "\(Int($0.width))x\(Int($0.height))" } ?? "unknown")")
      Text("Generated tiles: \(tileCount)")

      if let error {
        Text("Error: \(MaterializePDFErrorPolicy.diagnosticCode(error))")
          .foregroundStyle(.red)
        Text(error.localizedDescription)
          .foregroundStyle(.red)
        Text("Retryable: \(MaterializePDFErrorPolicy.isRetryable(error) ? "true" : "false")")
          .font(.caption)
          .foregroundStyle(.red)
      }
    }
    .font(.caption)
    .frame(maxWidth: .infinity, alignment: .leading)
  }

  @MainActor
  private func open() async {
    isBusy = true
    error = nil
    status = "Opening \(source.identifier)..."

    do {
      close()
      let opened = try await loader.loadSession(source)
      session = opened
      pageCount = opened.pageCount
      pageIndex = 0
      pageInfo = opened.pageInfo(pageIndex: 0)
      status = "Opened \(source.identifier)."
    } catch let materializeError as MaterializePDFError {
      error = materializeError
      status = "Open failed."
    } catch {
      let materializeError = MaterializePDFError.network("Unable to open PDF document")
      self.error = materializeError
      status = "Open failed."
    }

    isBusy = false
  }

  @MainActor
  private func renderPage() async {
    guard let session else { return }
    isBusy = true
    error = nil

    do {
      let rendered = try session.renderPage(
        MaterializePDFPageRenderRequest(pageIndex: pageIndex, scale: 2)
      )
      renderedImage = UIImage(cgImage: rendered.image)
      pageInfo = rendered.pageInfo
      status = "Rendered page \(pageIndex + 1) at 2x."
    } catch let materializeError as MaterializePDFError {
      error = materializeError
      status = "Render failed."
    } catch {
      error = .renderFailed(pageIndex: pageIndex, message: "Unable to render page")
      status = "Render failed."
    }

    isBusy = false
  }

  @MainActor
  private func renderCenterTile() async {
    guard let session,
          let info = session.pageInfo(pageIndex: pageIndex) else {
      error = .sourceUnavailable("Page info is unavailable")
      return
    }

    isBusy = true
    error = nil

    let rect = MaterializePDFPageRect(
      left: info.width * 0.25,
      top: info.height * 0.25,
      right: info.width * 0.75,
      bottom: info.height * 0.75
    )

    do {
      let rendered = try session.renderTile(
        MaterializePDFTileRequest(
          pageIndex: pageIndex,
          sourceRect: rect,
          outputWidth: 768,
          outputHeight: 768
        )
      )
      renderedImage = UIImage(cgImage: rendered.image)
      pageInfo = rendered.pageInfo
      status = "Rendered center tile for page \(pageIndex + 1)."
    } catch let materializeError as MaterializePDFError {
      error = materializeError
      status = "Tile render failed."
    } catch {
      error = .renderFailed(pageIndex: pageIndex, message: "Unable to render tile")
      status = "Tile render failed."
    }

    isBusy = false
  }

  @MainActor
  private func refreshPageInfo() {
    guard let session else { return }
    pageInfo = session.pageInfo(pageIndex: pageIndex)
    status = "Loaded pageInfo(\(pageIndex))."
  }

  @MainActor
  private func selectPage(_ targetPage: Int) {
    pageIndex = targetPage
    refreshPageInfo()
  }

  @MainActor
  private func generateTileGrid() {
    guard let info = pageInfo else {
      error = .sourceUnavailable("Page info is required before generating tiles")
      return
    }

    let requests = MaterializePDFTileGrid.fixedSizeTiles(
      pageInfo: info,
      tileSize: 512,
      renderScale: 2
    )
    tileCount = requests.count
    status = "Generated \(requests.count) tile requests."
  }

  @MainActor
  private func close() {
    session?.close()
    session = nil
    renderedImage = nil
    pageInfo = nil
    pageCount = 0
    tileCount = 0
    status = "Closed document."
  }
}
