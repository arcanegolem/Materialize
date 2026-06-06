import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.android.kotlin.multiplatform.library) apply false
  alias(libs.plugins.compose.multiplatform) apply false
  alias(libs.plugins.jreleaser) apply false
  alias(libs.plugins.dokka) apply false
}

allprojects {
  group = "io.github.arcanegolem"
  version = "1.1.0-SNAPSHOT"
}

subprojects {
  plugins.withId("maven-publish") {
    extensions.configure<PublishingExtension>("publishing") {
      repositories {
        maven {
          name = "localStaging"
          url = layout.buildDirectory.dir("staging-deploy").get().asFile.toURI()
        }
      }

      publications.withType<MavenPublication>().configureEach {
        pom {
          name.set("Materialize ${project.name}")
          description.set("PDF rendering, loading, caching, and Compose Multiplatform viewer primitives.")
          url.set("https://github.com/arcanegolem/Materialize")

          issueManagement {
            system.set("GitHub Issues")
            url.set("https://github.com/arcanegolem/Materialize/issues")
          }

          scm {
            url.set("https://github.com/arcanegolem/Materialize")
            connection.set("scm:git:https://github.com/arcanegolem/Materialize.git")
            developerConnection.set("scm:git:ssh://git@github.com/arcanegolem/Materialize.git")
          }

          licenses {
            license {
              name.set("MIT License")
              url.set("https://github.com/arcanegolem/Materialize/blob/master/LICENSE")
              distribution.set("repo")
            }
          }

          developers {
            developer {
              id.set("arcanegolem")
              name.set("Mikhail Kleyzer")
              email.set("dopeflipper@gmail.com")
            }
          }
        }
      }
    }
  }
}
