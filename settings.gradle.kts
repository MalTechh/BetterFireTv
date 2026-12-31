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
rootProject.name = "BetterFireTv"
include(":app")
// Emulator-only test fixtures (never installed on real TVs).
include(":fixtures:player", ":fixtures:fakehome", ":fixtures:fakegooglehome")
