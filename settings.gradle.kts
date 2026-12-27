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

rootProject.name = "dumbBudget"

include(":app")
include(":core:model")
include(":core:common")
include(":core:database")
include(":core:ai")
include(":feature:dashboard")
include(":feature:transactions")
include(":feature:cards")
include(":feature:analytics")
include(":feature:settings")
