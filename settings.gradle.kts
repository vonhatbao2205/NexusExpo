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

rootProject.name = "NexusExpo"

include(":app")
include(":core:model")
include(":core:map-engine")
include(":core:designsystem")
include(":core:data")
include(":core:routing")
include(":feature:venue3d")
include(":baselineprofile")
