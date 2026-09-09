import java.util.Properties
import org.gradle.api.tasks.Copy

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing comes from keystore.properties, which is never committed.
// Locally: copy keystore.properties.example -> keystore.properties and fill it in.
// In CI: the release workflow writes this file from GitHub Actions secrets before the build.
// See docs/SIGNING.md.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val hasReleaseSigning = keystoreProperties.containsKey("storeFile")

// versionCode/versionName are driven by CI (see docs/VERSIONING.md) and default to
// safe local-dev values so a plain `./gradlew assembleDebug` always works.
val ciVersionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 1
val ciVersionName = System.getenv("APP_VERSION_NAME") ?: "0.1.0-dev"

// Anthropic API key, baked in at build time from a GitHub Actions secret -- never
// committed. Blank in local/CI debug builds without the secret, which
// assistantConfigFromBuildConfig() treats as "fall back to the fake engine" rather than
// crashing. See docs/AI_HANDOFF.md and assistant/AssistantConfig.kt.
val anthropicApiKey = System.getenv("ANTHROPIC_API_KEY") ?: ""

// Which AssistantEngine backend to build with -- see assistant/AssistantConfig.kt.
// Only "claude" has a real implementation today; anything else falls back to
// FakeAssistantEngine. Exists so adding a second provider is a build-time switch, not a
// code change to RokidAssistantApp.kt.
val assistantProvider = System.getenv("ASSISTANT_PROVIDER") ?: "claude"

android {
    namespace = "com.sunlitlabs.rokidassistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sunlitlabs.rokidassistant"
        // CXR-L (Rokid's phone-side SDK) declares minSdk 28; see docs/ROKID_RESEARCH.md.
        minSdk = 28
        targetSdk = 35
        versionCode = ciVersionCode
        versionName = ciVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "ANTHROPIC_API_KEY", "\"$anthropicApiKey\"")
        buildConfigField("String", "ASSISTANT_PROVIDER", "\"$assistantProvider\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                // Resolved against the repo root, since keystore.properties itself lives there.
                storeFile = rootProject.file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            // anthropic-java pulls in Apache HttpClient5 as an unused alternate
            // transport (we only use AnthropicOkHttpClient); its jars collide on
            // these META-INF files.
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE*"
            excludes += "/META-INF/NOTICE*"
        }
    }
}

// Bundles the throwaway spike-shell debug APK into this app's assets so the Companion
// can trigger CXR-L CUSTOM_APP sideload itself (see RokidGlassesBridge.sideloadAndLaunch
// and docs/SHELL_SPIKE_CHECKLIST.md) without any manual adb step. Gitignored (*.apk);
// regenerated on every build.
val copySpikeShellApk = tasks.register<Copy>("copySpikeShellApk") {
    dependsOn(":spike-shell:assembleDebug")
    from(project(":spike-shell").layout.buildDirectory.dir("outputs/apk/debug"))
    include("spike-shell-debug.apk")
    into("src/main/assets")
}
tasks.named("preBuild") {
    dependsOn(copySpikeShellApk)
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    // Rokid CXR-L: phone-side SDK, mediated through the Hi Rokid app. Used only by
    // RokidGlassesBridge; every other class in the app depends on the GlassesBridge
    // interface, never on this directly. See docs/ROKID_RESEARCH.md and glasses/README.md.
    implementation("com.rokid.cxr:client-l:1.1.1")

    // Real assistant backend. See assistant/ClaudeAssistantEngine.kt.
    implementation(libs.anthropic.java)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
