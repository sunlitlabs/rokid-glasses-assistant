// Throwaway module -- see docs/SHELL_SPIKE_CHECKLIST.md. Deliberately dependency-light
// (plain Views, no Compose) since this runs on YodaOS-Sprite, an environment we have no
// prior compatibility data for.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.sunlitlabs.rokidassistant.shellspike"
    compileSdk = 35

    defaultConfig {
        // Changed whenever the glasses app changes: CXR-L only launches an app that is
        // already installed, it does not update it.
        applicationId = "com.sunlitlabs.rokidassistant.shell2"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "spike"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.core.ktx)
    implementation("com.rokid.cxr:cxr-service-bridge:1.11")
}
