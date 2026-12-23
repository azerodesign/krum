plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.azerostudio.krum"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.azerostudio.krum"
        minSdk = 26
        targetSdk = 34
        versionCode = 11
        versionName = "1.8.2"
    }

    signingConfigs {
        create("stable") {
            // Tanda tangan STABIL mulai v1.5.0 (pola Kadan): keystore
            // dari GitHub Secrets di CI / env yang sama di build lokal,
            // supaya update in-app tidak bentrok tanda tangan.
            // Rilis <= v1.4.0 cert-nya beda-beda tiap build; jangan
            // ulangi. Tanpa env, fallback debug biasa (compile-check).
            val ksPath = System.getenv("KRUM_KEYSTORE_PATH")
            if (ksPath != null) {
                storeFile = file(ksPath)
                storePassword = System.getenv("KRUM_KEYSTORE_PASSWORD")
                keyAlias = "krum"
                keyPassword = System.getenv("KRUM_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (System.getenv("KRUM_KEYSTORE_PATH") != null) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
        debug {
            isMinifyEnabled = false
            if (System.getenv("KRUM_KEYSTORE_PATH") != null) {
                signingConfig = signingConfigs.getByName("stable")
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
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
}
