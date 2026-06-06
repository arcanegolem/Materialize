plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.maven.publish)
  alias(libs.plugins.dokka)
}

val dokkaJavadocJar by tasks.registering(Jar::class) {
  dependsOn(tasks.named("dokkaGenerateHtml"))
  archiveClassifier.set("javadoc")
  from(layout.buildDirectory.dir("dokka/html"))
}

android {
  namespace = "arcanegolem.materialize.android"
  compileSdk = 37

  defaultConfig {
    minSdk = 24
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    consumerProguardFiles("consumer-rules.pro")
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  publishing {
    singleVariant("release") {
      withSourcesJar()
    }
  }
}

dependencies {
  api(project(":materialize-core"))
  implementation(libs.androidx.core.ktx)

  testImplementation(libs.junit)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.core.ktx)
  androidTestImplementation(libs.kotlinx.coroutines.core)
}

publishing {
  publications {
    create<MavenPublication>("release") {
      artifactId = "materialize-android"
      artifact(dokkaJavadocJar)

      afterEvaluate {
        from(components["release"])
      }
    }
  }
}
