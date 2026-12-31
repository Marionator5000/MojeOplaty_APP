import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

val numer = Properties().apply { rootProject.file("version.properties").inputStream().use(::load) }.getProperty("N").trim().toInt()

// Jawny odcisk certyfikatu z DECYZJE.md. Aktualizacja z innym podpisem jest odrzucana.
val odciskKlucza = "8ba5cc314ce1d619d8178a0200240df77fc3d3681ca6d1db3b4b1cb99b2274f5"

// Klucz istnieje tylko w środowisku wydań na GitHubie. Bez niego wydanie powstaje niepodpisane.
val plikKlucza = providers.environmentVariable("KEYSTORE_PLIK").orNull
val hasloKlucza = providers.environmentVariable("KEYSTORE_PASSWORD").orNull

android {
    namespace = "io.github.marionator5000.rachunki"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.marionator5000.rachunki"
        minSdk = 36
        targetSdk = 37
        versionCode = numer
        versionName = "${numer / 1000}.${(numer % 1000).toString().padStart(3, '0')}"
        buildConfigField("String", "WARIANT", "\"github\"")
        buildConfigField("String", "ODCISK_KLUCZA", "\"$odciskKlucza\"")
    }

    val podpisWydania = if (plikKlucza != null && hasloKlucza != null) {
        signingConfigs.create("wydanie") {
            storeFile = file(plikKlucza)
            storeType = "PKCS12"
            storePassword = hasloKlucza
            keyAlias = "moje-oplaty"
            keyPassword = hasloKlucza
        }
    } else {
        null
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".test"
            buildConfigField("boolean", "AKTUALIZACJE", "false")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = podpisWydania
            buildConfigField("boolean", "AKTUALIZACJE", "true")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        localeFilters += "pl"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        warningsAsErrors = true
        // Wersje bibliotek zmieniamy raz na kwartał, a nie wtedy, gdy akurat wyjdzie nowsza.
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

// Schemat każdej wersji bazy zostaje w repozytorium. Na nim opierają się testy migracji.
room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.datastore.preferences)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.auth)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime)

    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.work.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.compose.ui.test.junit4)
}
