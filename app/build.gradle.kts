plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.sanivox"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.sanivox"
        minSdk = 24
        targetSdk = 35
        versionCode = 14
        versionName = "1.8.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    }
    // Con Kotlin 2.0 y el plugin org.jetbrains.kotlin.plugin.compose ya no hace falta composeOptions.

    androidResources {
        // Los ficheros del modelo Vosk se guardan sin comprimir en el APK: la copia inicial es más rápida.
        noCompress += listOf("fst", "mdl", "raw", "int", "mat", "dubm", "ie", "stats", "conf", "txt", "json", "bin")
    }

    testOptions {
        // Las pruebas unitarias usan clases de Android (org.json) sin emulador.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    // Desbloqueo con huella, cara o PIN del dispositivo
    implementation(libs.androidx.biometric)
    // biometric 1.1.0 trae fragment 1.2.5, que falla al pedir permisos con registerForActivityResult
    implementation(libs.androidx.fragment)

    // Vosk: reconocimiento de voz sin conexión
    implementation(libs.vosk.android)

    // Pruebas
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303") // implementación real de org.json para las pruebas en la JVM
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
