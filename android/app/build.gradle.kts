import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing key. keystore.properties sits next to settings.gradle.kts and is not in git.
// Without it, release builds are left unsigned (debug builds always work).
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
}

// Microsoft sign-in (personal assistant). Read from local.properties, which is not in git, or from -P on the
// command line. The client ID is a public identifier, not a secret; there is no client secret anywhere.
// Without these values the app builds normally and the Microsoft button says "not configured".
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun localSetting(name: String): String =
    (localProperties.getProperty(name) ?: providers.gradleProperty(name).orNull ?: "").trim()

val msalClientId = localSetting("msal.clientId").also {
    require(it.isEmpty() || Regex("^[0-9a-fA-F-]{36}$").matches(it)) { "msal.clientId must be a GUID (Application (client) ID)" }
}
fun msalSignatureHash(buildType: String): String = localSetting("msal.signatureHash.$buildType").also {
    require(it.isEmpty() || Regex("^[A-Za-z0-9+/]{27}=$").matches(it)) {
        "msal.signatureHash.$buildType must be the Base64 SHA-1 signature hash (28 characters ending with =)"
    }
}

android {
    namespace = "com.expensetracker.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.expensetracker.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"

        buildConfigField("String", "MSAL_CLIENT_ID", "\"$msalClientId\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Debug builds install as a separate app next to the installed release,
            // so testing never replaces it or touches its expense data.
            applicationIdSuffix = ".debug"
            val hash = msalSignatureHash("debug")
            buildConfigField("String", "MSAL_SIGNATURE_HASH", "\"$hash\"")
            manifestPlaceholders["msalSignatureHash"] = hash.ifEmpty { "not-configured" }
        }
        release {
            val hash = msalSignatureHash("release")
            buildConfigField("String", "MSAL_SIGNATURE_HASH", "\"$hash\"")
            manifestPlaceholders["msalSignatureHash"] = hash.ifEmpty { "not-configured" }
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        // Lets the Robolectric UI tests load the app's real resources.
        unitTests.isIncludeAndroidResources = true
        // Optional: ./gradlew testDebugUnitTest -Pscreenshots=<folder> saves screenshots of the UI tests.
        unitTests.all { test ->
            project.findProperty("screenshots")?.let { test.systemProperty("screenshots", it.toString()) }
        }
    }
}

// Room writes each database version's schema here (kept in git), so migrations can be checked against it.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Personal assistant: Google sign-in/authorization (official Google Identity Services). No client secret.
    implementation(libs.google.play.services.auth)
    // Personal assistant: Microsoft sign-in (official MSAL for Android). Public client, no client secret.
    implementation(libs.microsoft.msal)
    // Add from image: on-device OCR. The image never leaves the phone.
    implementation(libs.mlkit.text.recognition)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
