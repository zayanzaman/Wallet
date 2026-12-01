import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Release signing. Secrets are never committed:
//  * locally: keystore.properties in the project root (git-ignored), keys: storeFile, storePassword, keyAlias, keyPassword
//  * CI: environment variables WALLET_KEYSTORE_FILE, WALLET_KEYSTORE_PASSWORD, WALLET_KEY_ALIAS, WALLET_KEY_PASSWORD
//    (filled from encrypted GitHub Actions secrets, see .github/workflows/release.yml)
// Without either, release builds are produced unsigned.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(prop: String, env: String): String? = (keystoreProps.getProperty(prop) ?: System.getenv(env))?.trim()?.takeIf { it.isNotEmpty() }
val releaseStoreFile = signingValue("storeFile", "WALLET_KEYSTORE_FILE")
val hasReleaseSigning = releaseStoreFile != null && signingValue("storePassword", "WALLET_KEYSTORE_PASSWORD") != null

android {
    namespace = "com.zxn.wallet"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.zxn.wallet"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Offline AI model: public, hash-pinned values from gradle.properties (see ModelSpec).
        fun prop(name: String) = (project.findProperty(name) as String?).orEmpty().trim()
        buildConfigField("String", "MODEL_FILE", "\"${prop("wallet.modelFile")}\"")
        buildConfigField("String", "MODEL_URL", "\"${prop("wallet.modelUrl")}\"")
        buildConfigField("String", "MODEL_SHA256", "\"${prop("wallet.modelSha256").lowercase()}\"")
        buildConfigField("long", "MODEL_BYTES", "${prop("wallet.modelBytes").toLongOrNull() ?: 0L}L")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = signingValue("storePassword", "WALLET_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "WALLET_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "WALLET_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Per-app language support: adding res/values-xx/strings.xml is enough, the locale list is generated.
    androidResources { generateLocaleConfig = true }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // The offline model needs a 64-bit CPU, so don't ship the (large) 32-bit runtime at all.
        jniLibs.excludes += listOf("lib/armeabi-v7a/libllm_inference_engine_jni.so", "lib/x86/libllm_inference_engine_jni.so")
        // Compress native libs inside the APK (much smaller download; extracted once on install).
        jniLibs.useLegacyPackaging = true
    }
    // Room schema JSONs (app/schemas) are committed and used by migration tests.
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    // Reproducible, privacy-friendly APKs: no dependency metadata blob signed by Google in the APK (F-Droid friendly).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

// Release builds ship the offline-AI runtime for phones (arm64) only; debug keeps x86_64 for emulators.
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.packaging.jniLibs.excludes.add("lib/x86_64/libllm_inference_engine_jni.so")
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    // On-device Gemini Nano via Android AICore (optional "smart mode" of the assistant)
    implementation(libs.mlkit.genai.prompt)
    // Optional offline model (Qwen 2.5 0.5B) via MediaPipe LLM Inference; only used after the user opts in
    implementation(libs.mediapipe.tasks.genai)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
}
