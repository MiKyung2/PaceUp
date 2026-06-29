pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "PaceUp"
include(":app")
include(":core:model")
include(":core:database")
include(":core:audio")
include(":core:timing")
include(":core:service")
include(":core:designsystem")
include(":feature:metronome")
include(":feature:training")
include(":feature:settings")
include(":feature:calendar")
