plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.nearer.app"
    // Runtime minSdk/targetSdk remain unchanged.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nearer.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 14
        versionName = "0.5.5"
        buildConfigField("String", "NEARER_API_BASE_URL", "\"${project.findProperty("nearerApiBaseUrl") ?: ""}\"")
        buildConfigField("String", "NEARER_ROOMS_FUNCTION_URL", "\"${project.findProperty("nearerRoomsFunctionUrl") ?: "https://pyajonhdhrmxcfrngqsx.supabase.co/functions/v1/nearer-rooms"}\"")
        buildConfigField("String", "NEARER_SUPABASE_URL", "\"${project.findProperty("nearerSupabaseUrl") ?: "https://pyajonhdhrmxcfrngqsx.supabase.co"}\"")
        buildConfigField("String", "NEARER_SUPABASE_PUBLISHABLE_KEY", "\"${project.findProperty("nearerSupabasePublishableKey") ?: "sb_publishable_2_iohj8wZbvGQGJtGV1MQA_58jzf25H"}\"")
        buildConfigField("String", "NEARER_UPDATE_DOWNLOAD_HOST", "\"${project.findProperty("nearerUpdateDownloadHost") ?: ""}\"")
        buildConfigField("String", "NEARER_RELEASES_URL", "\"${project.findProperty("nearerReleasesUrl") ?: listOf("https:", "", "github.com", "giftrush30-hub", "Nearer", "releases").joinToString("/")}\"")
        buildConfigField("String", "NEARER_VOICE_BUCKET_NAME", "\"${project.findProperty("nearerVoiceBucketName") ?: ""}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric's instrumented Android framework jars are large. Maven Central
        // rate-limits parallel CI downloads, so prefer Google's Maven Central mirror.
        // The mirror is maintained for Maven Central artifacts and is used upstream by
        // Robolectric itself; it avoids repeatedly failing CI with HTTP 429 responses.
        unitTests.all {
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2"
            )
            it.systemProperty("robolectric.dependency.repo.id", "google-maven-central")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }


    signingConfigs {
        create("release") {
            // Values are supplied only by GitHub Actions secrets at release-build time.
            storeFile = file(System.getenv("ANDROID_KEYSTORE_PATH") ?: "nearer-release.jks")
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            // Let R8 remove unreachable code and optimize bytecode for release APKs.
            // Resource shrinking is enabled only together with code shrinking.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt")
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.google.android.gms:play-services-nearby:19.5.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.documentfile:documentfile:1.0.1")
    // PATCH-capable HTTP client for direct Supabase TUS resumable media uploads.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    // JVM tests exercise Android-compatible JSON codecs without android.jar stubs.
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
