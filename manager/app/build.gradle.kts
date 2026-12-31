plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.sanehyuke.yamuzisu"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.sanehyuke.yamuzisu"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "2.3.2"
    }

    val signingFile = providers.environmentVariable("YAMUZISU_KEYSTORE_FILE").orNull
    if (signingFile != null) {
        signingConfigs {
            create("otaRelease") {
                storeFile = file(signingFile)
                storeType = "PKCS12"
                storePassword = providers.environmentVariable("YAMUZISU_STORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("YAMUZISU_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("YAMUZISU_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            if (signingFile != null) signingConfig = signingConfigs.getByName("otaRelease")
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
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

    // YamuziSU native bridge (JNI supercall via prctl)
    externalNativeBuild {
        cmake {
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
