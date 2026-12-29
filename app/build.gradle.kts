plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.orcun.tercuman"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.orcun.tercuman"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-beta.1"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signed with the debug key so the APK can be sideloaded without a keystore.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        // sherpa-onnx's JNI calls the TTS callback as invoke([F)Ljava/lang/Integer;, which only
        // exists on class-based lambdas (Kotlin 2 defaults to invokedynamic lambdas).
        freeCompilerArgs += "-Xlambdas=class"
    }
    buildFeatures { buildConfig = true }
    androidResources { noCompress += "onnx" }
}

dependencies {
    implementation(files("libs/sherpa-onnx-2.0.3.aar"))
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
}
