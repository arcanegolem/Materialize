import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.maven.publish)
  alias(libs.plugins.dokka)
}

kotlin {
  @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
  abiValidation {
    enabled.set(true)
  }

  android {
    namespace = "arcanegolem.materialize.filekit"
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
      api(project(":materialize-core"))
      api(libs.filekit.core)
    }
    androidMain.dependencies {
      api(project(":materialize-android"))
    }
    commonTest.dependencies {
      implementation(kotlin("test"))
    }
  }
}
