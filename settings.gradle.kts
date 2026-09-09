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
// Throwaway minimal app sideloaded onto the glasses themselves to answer
// docs/SHELL_SPIKE_CHECKLIST.md -- not distributed, not part of release.yml. See
// docs/AI_HANDOFF.md for why this exists before a real :glasses-shell module does.
include(":spike-shell")
