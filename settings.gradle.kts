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
        // Rokid's public Maven repository, required for the CXR-L SDK (com.rokid.cxr:client-l).
        // See docs/ROKID_RESEARCH.md for details.
        maven { url = uri("https://maven.rokid.com/repository/maven-public/") }
    }
}

rootProject.name = "rokid-glasses-assistant"
include(":app")
