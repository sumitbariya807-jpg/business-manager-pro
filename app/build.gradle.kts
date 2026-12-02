plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.businessmanager"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.businessmanager"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "1.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Room writes a JSON copy of every schema version here.
        // These files are needed to write and test database migrations later.
        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf(
                    "room.schemaLocation" to "$projectDir/schemas",
                    "room.incremental" to "true"
                )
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
        }
    }

    // Lets MigrationTest read the exported schema JSON files (app/schemas/...).
    sourceSets {
        getByName("androidTest") {
            assets.srcDirs(files("$projectDir/schemas"))
        }
    }

    // BuildConfig.VERSION_NAME is written into backups.
    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Core UI
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.coordinatorlayout)
    implementation(libs.recyclerview)

    // Navigation Component
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)

    // MVVM: ViewModel + LiveData
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)

    // Room (SQLite) — Java uses annotationProcessor, not kapt/ksp
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)

    // Background work (payment reminders, Phase 7)
    implementation(libs.work.runtime)

    // Charts
    implementation(libs.mpandroidchart)

    // App lock (Phase 11) and settings screens (Phase 14)
    implementation(libs.biometric)
    implementation(libs.preference)

    // Tests
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.test.core)
}
