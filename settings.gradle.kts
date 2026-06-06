pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}
dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "Materialize"
include(":materialize")
include(":materialize-core")
include(":materialize-android")
include(":materialize-compose")
include(":materialize-filekit")
include(":sample-kmp")
include(":sample-kmp-android")
include(":benchmark")
