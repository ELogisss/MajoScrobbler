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

rootProject.name = "MajoScrobbler"
include(":app", ":data")

// El cliente de la API vive como build independiente (PR #4); se consume por sustitución
// de dependencia para no tocar su catálogo ni su wrapper.
includeBuild("maloja-api") {
    dependencySubstitution {
        substitute(module("dev.elogisss.majoscrobbler:maloja-api")).using(project(":"))
    }
}
