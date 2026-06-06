import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  android {
    namespace = "arcanegolem.materialize.sample.kmp"
    compileSdk = 37
    minSdk = 24

    withHostTestBuilder {}.configure {}

    compilerOptions {
      jvmTarget.set(JvmTarget.JVM_17)
    }
  }

  iosArm64()
  iosSimulatorArm64()

  sourceSets {
    commonMain.dependencies {
      implementation(project(":materialize-core"))
      implementation(project(":materialize-compose"))
      implementation(libs.androidx.navigation3.runtime)
      implementation(libs.androidx.navigation3.ui)
      implementation(libs.kotlinx.serialization.core)
      implementation(compose.runtime)
      implementation(compose.foundation)
      implementation(compose.material3)
      implementation(compose.materialIconsExtended)
      implementation(compose.ui)
    }
    androidMain.dependencies {
      implementation(project(":materialize-android"))
    }
    commonTest.dependencies {
      implementation(kotlin("test"))
    }
  }
}
