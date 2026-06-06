package arcanegolem.materialize.sample.android

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test

class SampleKmpActivityTest {
  @get:Rule
  val compose = createAndroidComposeRule<SampleKmpActivity>()

  @Test
  fun apiLabShowsDocumentControls() {
    openApiDemo()

    compose.onNodeWithText("API lab").assertIsDisplayed()
    compose.onNodeWithText("Lazy viewer").assertIsDisplayed()

    compose.waitUntil(timeoutMillis = 8_000) {
      compose.onAllNodesWithText("Full").fetchSemanticsNodes().isNotEmpty() &&
        compose.onAllNodesWithText("Tile").fetchSemanticsNodes().isNotEmpty()
    }

    compose.onNodeWithText("Full").assertIsDisplayed()
    compose.onNodeWithText("Tile").assertIsDisplayed()
  }

  @Test
  fun lazyViewerTabOpensDocumentAndShowsBoundedCacheStatus() {
    openApiDemo()

    compose.onNodeWithText("Lazy viewer").performClick()

    compose.waitUntil(timeoutMillis = 10_000) {
      compose.onAllNodesWithText("LazyColumn pinch viewer")
        .fetchSemanticsNodes()
        .isNotEmpty()
    }

    compose.onNodeWithTag("lazy-viewer-status").assertIsDisplayed()
    compose.onNodeWithTag("lazy-viewer-list").assertIsDisplayed()
    compose.waitUntil(timeoutMillis = 10_000) {
      compose.onAllNodesWithText("Reset").fetchSemanticsNodes().isNotEmpty()
    }
  }

  @Test
  fun commonViewerTabUsesSharedComposeEntryPoint() {
    openApiDemo()

    compose.onNodeWithText("Common viewer").performClick()

    compose.waitUntil(timeoutMillis = 10_000) {
      compose.onAllNodesWithTag("common-entry-viewer")
        .fetchSemanticsNodes()
        .isNotEmpty()
    }

    compose.onNodeWithTag("common-entry-viewer").assertIsDisplayed()
  }

  @Test
  fun capturesSampleTabScreenshots() {
    compose.waitUntil(timeoutMillis = 8_000) {
      compose.onAllNodesWithText("Materialize KMP Sample").fetchSemanticsNodes().isNotEmpty()
    }
    captureScreenshot("sample-menu.png")

    openApiDemo()

    compose.waitUntil(timeoutMillis = 8_000) {
      compose.onAllNodesWithText("API lab").fetchSemanticsNodes().isNotEmpty()
    }
    captureScreenshot("sample-tab-api-lab.png")

    compose.onNodeWithText("Lazy viewer").performClick()
    compose.waitUntil(timeoutMillis = 10_000) {
      compose.onAllNodesWithText("LazyColumn pinch viewer").fetchSemanticsNodes().isNotEmpty()
    }
    captureScreenshot("sample-tab-lazy-viewer.png")

    compose.onNodeWithText("Common viewer").performClick()
    compose.waitUntil(timeoutMillis = 10_000) {
      compose.onAllNodesWithTag("common-entry-viewer").fetchSemanticsNodes().isNotEmpty()
    }
    captureScreenshot("sample-tab-common-viewer.png")
  }

  @Test
  fun lazyViewerAcceptsPinchGestureWithoutCrashing() {
    openApiDemo()

    compose.onNodeWithText("Lazy viewer").performClick()
    compose.waitUntil(timeoutMillis = 10_000) {
      compose.onAllNodesWithText("LazyColumn pinch viewer")
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    waitForLazyViewerList()

    compose.onNodeWithTag("lazy-viewer-list").performHorizontalPinchOut()

    assertLazyViewerReachedHighZoom()

    val holdAfterPinchMillis = InstrumentationRegistry.getArguments()
      .getString("holdAfterPinchMillis")
      ?.toLongOrNull()
      ?: 0L
    if (holdAfterPinchMillis > 0L) {
      Thread.sleep(holdAfterPinchMillis)
    }
  }

  @Test
  fun lazyViewerAcceptsVerticalPinchGestureWithoutLazyColumnStealingScroll() {
    openApiDemo()

    compose.onNodeWithText("Lazy viewer").performClick()
    compose.waitUntil(timeoutMillis = 10_000) {
      compose.onAllNodesWithText("LazyColumn pinch viewer")
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    waitForLazyViewerList()

    compose.onNodeWithTag("lazy-viewer-list").performVerticalPinchOut()

    assertLazyViewerReachedHighZoom()
  }

  @Test
  fun remotePdfShowcaseRouteShowsRendererTabs() {
    compose.waitUntil(timeoutMillis = 8_000) {
      compose.onAllNodesWithText("Remote PDF renderers").fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithText("Remote PDF renderers").performClick()

    compose.waitUntil(timeoutMillis = 8_000) {
      compose.onAllNodesWithText("Library").fetchSemanticsNodes().isNotEmpty() &&
        compose.onAllNodesWithText("Custom").fetchSemanticsNodes().isNotEmpty() &&
        compose.onAllNodesWithText("Pager").fetchSemanticsNodes().isNotEmpty()
    }

    compose.onNodeWithTag("remote-pdf-showcase").assertIsDisplayed()
  }

  @Test
  fun cachedRemotePdfRouteShowsCacheControls() {
    compose.waitUntil(timeoutMillis = 8_000) {
      compose.onAllNodesWithText("Cached remote PDF").fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithText("Cached remote PDF").performClick()

    compose.waitUntil(timeoutMillis = 8_000) {
      compose.onAllNodesWithTag("cached-remote-pdf").fetchSemanticsNodes().isNotEmpty() &&
        compose.onAllNodesWithText("URL-backed cache demo").fetchSemanticsNodes().isNotEmpty()
    }

    compose.onNodeWithTag("cached-remote-pdf").assertIsDisplayed()
    compose.onNodeWithText("Clear Cache").assertIsDisplayed()
  }
}

private fun SampleKmpActivityTest.openApiDemo() {
  compose.waitUntil(timeoutMillis = 8_000) {
    compose.onAllNodesWithText("PDF API sample").fetchSemanticsNodes().isNotEmpty()
  }
  compose.onNodeWithText("PDF API sample").performClick()
}

private fun SampleKmpActivityTest.captureScreenshot(fileName: String) {
  val outputDir = File(compose.activity.getExternalFilesDir(null), "sample-tab-screenshots")
  outputDir.mkdirs()
  val output = File(outputDir, fileName)

  compose.runOnIdle {
    val view = compose.activity.window.decorView
    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).also(view::draw)
    output.outputStream().use { stream ->
      check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
    }
  }

  check(output.length() > 0L) { "Screenshot was not written: ${output.absolutePath}" }
}

private fun SampleKmpActivityTest.waitForLazyViewerList() {
  compose.waitUntil(timeoutMillis = 10_000) {
    compose.onAllNodesWithTag("lazy-viewer-list")
      .fetchSemanticsNodes()
      .isNotEmpty()
  }
}

private fun androidx.compose.ui.test.SemanticsNodeInteraction.performHorizontalPinchOut() {
  performTouchInput {
    val leftStart = Offset(center.x - width * 0.04f, center.y)
    val rightStart = Offset(center.x + width * 0.04f, center.y)
    val leftEnd = Offset(center.x - width * 0.42f, center.y)
    val rightEnd = Offset(center.x + width * 0.42f, center.y)

    performPinchOut(firstStart = leftStart, secondStart = rightStart, firstEnd = leftEnd, secondEnd = rightEnd)
  }
}

private fun androidx.compose.ui.test.SemanticsNodeInteraction.performVerticalPinchOut() {
  performTouchInput {
    val topStart = Offset(center.x, center.y - height * 0.04f)
    val bottomStart = Offset(center.x, center.y + height * 0.04f)
    val topEnd = Offset(center.x, center.y - height * 0.42f)
    val bottomEnd = Offset(center.x, center.y + height * 0.42f)

    performPinchOut(firstStart = topStart, secondStart = bottomStart, firstEnd = topEnd, secondEnd = bottomEnd)
  }
}

private fun androidx.compose.ui.test.TouchInjectionScope.performPinchOut(
  firstStart: Offset,
  secondStart: Offset,
  firstEnd: Offset,
  secondEnd: Offset,
) {
  down(0, firstStart)
  down(1, secondStart)
  repeat(10) { step ->
    val progress = (step + 1) / 10f
    moveTo(0, firstStart.lerp(firstEnd, progress))
    moveTo(1, secondStart.lerp(secondEnd, progress))
    advanceEventTime(16)
  }
  up(0)
  up(1)
}

private fun SampleKmpActivityTest.assertLazyViewerReachedHighZoom() {
  compose.waitForIdle()
  compose.onNodeWithText("LazyColumn pinch viewer").assertIsDisplayed()
  compose.waitUntil(timeoutMillis = 10_000) {
    compose.onAllNodes(hasText("zoom 600%", substring = true))
      .fetchSemanticsNodes()
      .isNotEmpty() &&
      compose.onAllNodes(hasContentDescription("high resolution tile", substring = true))
        .fetchSemanticsNodes()
        .isNotEmpty()
  }
}

private fun Offset.lerp(
  target: Offset,
  progress: Float,
): Offset {
  return Offset(
    x = x + (target.x - x) * progress,
    y = y + (target.y - y) * progress,
  )
}
