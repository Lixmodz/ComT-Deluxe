pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
    id("com.google.dagger.hilt.android") version "2.60.1" apply false
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "ComT-Deluxe"

// Register the ComT app against the settings directory explicitly before redirecting
// the root project to Nx2Arm's Android tree (whose relative paths are used by its build).
include(":app")
project(":app").projectDir = settingsDir.resolve("app")
rootProject.projectDir = settingsDir.resolve("vendor/nx2arm/android")
