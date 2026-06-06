package arcanegolem.materialize.filekit

import arcanegolem.materialize.core.PdfDocumentSource
import io.github.vinceglb.filekit.PlatformFile

data class FileKitPdfSource(
  val file: PlatformFile,
  override val identifier: String,
) : PdfDocumentSource

fun PlatformFile.asPdfDocumentSource(
  identifier: String,
): PdfDocumentSource = FileKitPdfSource(
  file = this,
  identifier = identifier,
)
