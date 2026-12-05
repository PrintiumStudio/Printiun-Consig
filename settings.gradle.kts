pluginManagement {
    repositories {
        // Only this marker is restricted: Maven Central bytes match the reviewed checksum.
        exclusiveContent {
            forRepository { mavenCentral() }
            filter { includeModule("org.jetbrains.kotlin.android", "org.jetbrains.kotlin.android.gradle.plugin") }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "PrintiumConsign"
include(":app")
