package arcanegolem.materialize.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SamplePdfMacrobenchmark {
  @get:Rule
  val benchmarkRule = MacrobenchmarkRule()

  @Test
  fun startup() {
    benchmarkRule.measureRepeated(
      packageName = PACKAGE_NAME,
      metrics = listOf(StartupTimingMetric()),
      compilationMode = compilationMode(),
      startupMode = StartupMode.COLD,
      iterations = 5,
    ) {
      pressHome()
      startActivityAndWait()
    }
  }

  @OptIn(ExperimentalMetricApi::class)
  @Test
  fun lazyViewerScrollAndRender() {
    benchmarkRule.measureRepeated(
      packageName = PACKAGE_NAME,
      metrics = listOf(
        FrameTimingMetric(),
        MemoryUsageMetric(MemoryUsageMetric.Mode.Last),
      ),
      compilationMode = compilationMode(),
      startupMode = StartupMode.WARM,
      iterations = 5,
      setupBlock = {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text("PDF API sample")), 5_000)
        checkNotNull(device.findObject(By.text("PDF API sample"))) {
          "PDF API sample menu entry was not found"
        }.click()
        device.wait(Until.hasObject(By.text("Lazy viewer")), 5_000)
        checkNotNull(device.findObject(By.text("Lazy viewer"))) {
          "Lazy viewer tab was not found"
        }.click()
        device.wait(Until.hasObject(By.text("LazyColumn pinch viewer")), 10_000)
      },
    ) {
      val viewer = checkNotNull(device.findObject(By.scrollable(true))) {
        "Scrollable lazy PDF viewer was not found"
      }
      repeat(3) {
        viewer.fling(Direction.DOWN)
        device.waitForIdle()
      }
      repeat(3) {
        viewer.fling(Direction.UP)
        device.waitForIdle()
      }
    }
  }

  private fun compilationMode(): CompilationMode =
    if (InstrumentationRegistry.getArguments().getString("materialize.benchmark.smoke") == "true") {
      CompilationMode.None()
    } else {
      CompilationMode.Partial()
    }

  private companion object {
    const val PACKAGE_NAME = "arcanegolem.materialize.sample.android"
  }
}
