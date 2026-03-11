plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.rfidcheckout.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rfidcheckout.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters.clear()
            abiFilters.add("armeabi-v7a")
        }

        buildConfigField("String", "SQUARE_ACCESS_TOKEN", "\"EAAAl1rRWvs54c4M4BEemymeeg6lUOclpwCbvYI9wIh_E0DUx3A8FhwvEzmVy6tZ\"")
        buildConfigField("String", "SQUARE_LOCATION_ID", "\"LS9DRAF3F9Y6Y\"")
        buildConfigField("String", "SQUARE_APPLICATION_ID", "\"sq0idp-BWTMWVmB6HedcbVt2nGtxg\"")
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            excludes.add("lib/arm64-v8a/**")
            excludes.add("lib/x86_64/**")
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(files("libs/UHF67_v3.6 copy.jar"))
    implementation(files("libs/ModuleAPI_J copy.jar"))
    implementation(files("libs/reader(1) copy.jar"))

    implementation(libs.square)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
