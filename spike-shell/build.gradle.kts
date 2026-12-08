// The glasses app. Deliberately dependency-light (plain Views, no Compose) since it runs
// on YodaOS-Sprite. The Companion bundles it and installs it over CXR-L.
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// The release key, when present (CI). The glasses only accept an update signed with the
// same key as the installed copy, and CI's throwaway debug key differs on every run.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.sunlitlabs.rokidassistant.shellspike"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sunlitlabs.rokidassistant.glasses"
        minSdk = 28
        targetSdk = 35
        versionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("APP_VERSION_NAME") ?: "dev"
    }

    signingConfigs {
        if (keystoreProperties.containsKey("storeFile")) {
            create("stable") {
                storeFile = rootProject.file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("stable")?.let { signingConfig = it }
        }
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
