import PDFKit
import SwiftUI

struct PDFKitView: UIViewRepresentable {
  let document: PDFDocument
  let configuration: MaterializePDFConfiguration

  func makeCoordinator() -> Coordinator {
    Coordinator()
  }

  func makeUIView(context: Context) -> PDFView {
    let view = PDFView()
    view.document = document
    applyConfiguration(to: view, context: context)
    return view
  }

  func updateUIView(_ uiView: PDFView, context: Context) {
    if uiView.document !== document {
      uiView.document = document
      context.coordinator.appliedInitialDocument = nil
      context.coordinator.appliedInitialPageIndex = nil
    }
    applyConfiguration(to: uiView, context: context)
  }

  private func applyConfiguration(to view: PDFView, context: Context) {
    view.autoScales = configuration.autoScales
    view.displayMode = configuration.displayMode.pdfDisplayMode
    view.displayDirection = configuration.pageDirection.pdfDisplayDirection

    if shouldApplyInitialPage(context: context),
       configuration.initialPageIndex > 0,
       let page = document.page(at: configuration.initialPageIndex) {
      view.go(to: page)
    }

    context.coordinator.appliedInitialDocument = document
    context.coordinator.appliedInitialPageIndex = configuration.initialPageIndex
  }

  private func shouldApplyInitialPage(context: Context) -> Bool {
    context.coordinator.appliedInitialDocument !== document ||
      context.coordinator.appliedInitialPageIndex != configuration.initialPageIndex
  }

  final class Coordinator {
    weak var appliedInitialDocument: PDFDocument?
    var appliedInitialPageIndex: Int?
  }
}

private extension MaterializePDFConfiguration.DisplayMode {
  var pdfDisplayMode: PDFDisplayMode {
    switch self {
    case .singlePage:
      return .singlePage
    case .singlePageContinuous:
      return .singlePageContinuous
    case .twoUp:
      return .twoUp
    case .twoUpContinuous:
      return .twoUpContinuous
    }
  }
}

private extension MaterializePDFConfiguration.PageDirection {
  var pdfDisplayDirection: PDFDisplayDirection {
    switch self {
    case .vertical:
      return .vertical
    case .horizontal:
      return .horizontal
    }
  }
}
