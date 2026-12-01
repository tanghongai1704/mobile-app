plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

// Backend selection for the demo:
//   debug   - in-process fake backend by default (unit/instrumented tests need no server)
//   release - the real server on the emulator host by default; override with
//             -Ponespace.apiBaseUrl=http://<host>:8080/v1/
//   either  - add -Ponespace.offline=true to build the offline fallback (fake backend)
val onespaceApiBaseUrl = (project.findProperty("onespace.apiBaseUrl") as String?).orEmpty().trim()
val onespaceOffline = (project.findProperty("onespace.offline") as String?)?.toBooleanStrictOrNull() ?: false
val demoServerUrl = "http://10.0.2.2:8080/v1/"

android {
    namespace = "com.example.onespace.core.network"
    compileSdk { version = release(37) }
    defaultConfig {
        minSdk = 26
    }
    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"${if (onespaceOffline) "" else onespaceApiBaseUrl}\"")
            buildConfigField("boolean", "USE_FAKE_BACKEND", (onespaceApiBaseUrl.isEmpty() || onespaceOffline).toString())
        }
        release {
            val url = if (onespaceOffline) "" else onespaceApiBaseUrl.ifEmpty { demoServerUrl }
            buildConfigField("String", "API_BASE_URL", "\"$url\"")
            buildConfigField("boolean", "USE_FAKE_BACKEND", (url.isEmpty()).toString())
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    api(libs.retrofit)
    api(libs.okhttp)
    api(libs.retrofit.kotlinx.serialization)
    api(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
