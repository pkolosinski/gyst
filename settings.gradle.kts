pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "gyst"

include(":shared")
include(":shared:arch-guard")
include(":shared:contract")
include(":sync-client")
include(":sync-test")
include(":server")
include(":server:app")
include(":server:db")
include(":server:modules:ping")
include(":android:app")
include(":android:modules:ping")
