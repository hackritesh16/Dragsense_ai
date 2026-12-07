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

rootProject.name = "DragSenseAI"

include(":app")
include(":core:model", ":core:data", ":core:ui")
include(":feature:home", ":feature:training", ":feature:calibration")
include(":feature:analysis", ":feature:history", ":feature:settings")
