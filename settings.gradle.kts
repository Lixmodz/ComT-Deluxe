pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("com.android.library") version "9.4.1" apply false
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

// Nx2Arm's Android build files are rooted here; set this before including the
// ComT app so Gradle resolves the included project against the final root directory.
rootProject.projectDir = settingsDir.resolve("vendor/nx2arm/android")
include(":app", ":peanuts-runtime")
project(":app").projectDir = settingsDir.resolve("app")
project(":peanuts-runtime").projectDir = settingsDir.resolve("peanuts-runtime")
