import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.paparazzi)
}

android {
    namespace = "nl.carroautomotive.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "nl.carroautomotive.launcher"
        minSdk = 24          // Android 7.0 — ook oudere Junsun-units
        targetSdk = 34
        versionCode = 22
        versionName = "2.0.1"

        // Standaard-pincode voor Dev Settings. Zet je eigen pin in carro.properties (staat niet in git):
        //   devPin=123456
        val carroProps = Properties().apply {
            rootProject.file("carro.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        val devPin = (carroProps.getProperty("devPin") ?: "0000").also {
            require(it.length in 4..8 && it.all(Char::isDigit)) { "devPin moet 4–8 cijfers zijn" }
        }
        buildConfigField("String", "DEFAULT_DEV_PIN", "\"$devPin\"")

        // Update-server: Carro haalt hier update.json op (zie tools/publish_update.py). Aanpasbaar via
        //   updateUrl=https://…/update.json   in carro.properties
        val updateUrl = (carroProps.getProperty("updateUrl")
            ?: "https://github.com/KomtGoedd/carro-carlauncher/releases/latest/download/update.json").also {
            require(it.startsWith("https://")) { "updateUrl moet https zijn" }
        }
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
    }

    // Release-signing: keystore.properties (niet in git) met storeFile/storePassword/keyAlias/keyPassword.
    // Ontbreekt dat bestand, dan wordt de release met de debug-sleutel getekend (alleen voor testen).
    val keystoreProps = rootProject.file("keystore.properties")
    signingConfigs {
        if (keystoreProps.exists()) {
            create("carro") {
                val p = Properties().apply { keystoreProps.inputStream().use { load(it) } }
                storeFile = rootProject.file(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
                // v1 (JAR) óók aanzetten: sommige goedkope headunits (Podofo e.d.) weigeren anders
                // met "chain validation failed". v1 + v2 + v3 = breedst compatibel.
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("carro") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        // bootanimation.zip moet ongecomprimeerd in de APK blijven
        noCompress += "zip"
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
