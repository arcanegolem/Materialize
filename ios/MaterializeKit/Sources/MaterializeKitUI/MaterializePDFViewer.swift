import MaterializeKit
import PDFKit
import SwiftUI

public struct MaterializePDFViewer: View {
  private let source: MaterializePDFSource
  private let configuration: MaterializePDFConfiguration
  private let loader: MaterializePDFLoader

  @State private var state: LoadState = .loading

  public init(
    source: MaterializePDFSource,
    configuration: MaterializePDFConfiguration = .init(),
    loader: MaterializePDFLoader = .init()
  ) {
    self.source = source
    self.configuration = configuration
    self.loader = loader
  }

  public var body: some View {
    Group {
      switch state {
      case .loading:
        ProgressView()

      case let .loaded(document):
        PDFKitView(
          document: document,
          configuration: configuration
        )
        .materializePDFChrome(configuration.chromeStyle)

      case let .failed(error):
        VStack(spacing: 12) {
          Text(error.localizedDescription)
            .multilineTextAlignment(.center)
          Button("Retry") {
            Task {
              await load()
            }
          }
        }
        .padding()
      }
    }
    .task(id: source.identifier) {
      await load()
    }
  }

  @MainActor
  private func load() async {
    state = .loading
    do {
      let document = try await loader.load(source)
      state = .loaded(document)
    } catch let error as MaterializePDFError {
      if error == .cancelled {
        return
      }
      state = .failed(error)
    } catch {
      state = .failed(.unknown("Unable to load PDF"))
    }
  }
}

private enum LoadState {
  case loading
  case loaded(PDFDocument)
  case failed(MaterializePDFError)
}

private extension View {
  @ViewBuilder
  func materializePDFChrome(_ style: MaterializePDFConfiguration.ChromeStyle) -> some View {
    switch style {
    case .system:
      self
    case .liquidGlass:
      self
        .background(.ultraThinMaterial)
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
    }
  }
}
