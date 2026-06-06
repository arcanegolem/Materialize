package arcanegolem.materialize.sample.kmp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
actual fun PlatformPdfLazyColumnExample(modifier: Modifier) {
  Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
    Text(
      text = "The KMP lazy viewer example is Android-backed here. Use ios/MaterializeKit for the native Swift/PDFKit viewer.",
      style = MaterialTheme.typography.bodyLarge,
    )
  }
}
