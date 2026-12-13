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
// Keep Nx2Arm's Android tree as the Gradle root for its relative asset/tool paths.
rootProject.projectDir = file("vendor/nx2arm/android")
include(":app")
// The ComT application module lives in the outer repository, not Nx2Arm's android/app.
project(":app").projectDir = settingsDir.resolve("app")
