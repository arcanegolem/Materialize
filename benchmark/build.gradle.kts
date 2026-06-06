plugins {
  id("com.android.test")
}

android {
  namespace = "arcanegolem.materialize.benchmark"
  compileSdk = 37

  defaultConfig {
    minSdk = 24
    targetSdk = 37
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    if (providers.gradleProperty("materialize.benchmark.allowEmulatorSmoke").map(String::toBoolean).getOrElse(false)) {
      testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] = "EMULATOR,DEBUGGABLE"
      testInstrumentationRunnerArguments["materialize.benchmark.smoke"] = "true"
    }
  }

  targetProjectPath = ":sample-kmp-android"
  experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
  implementation(libs.androidx.junit)
  implementation(libs.androidx.benchmark.macro.junit4)
  implementation(libs.androidx.uiautomator)
}
