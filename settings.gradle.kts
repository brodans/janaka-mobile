pluginManagement {
    repositories {
        google()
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

rootProject.name = "JANAKA-Mobile"

include(":androidApp", ":composeApp", ":core:domain", ":core:data")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
