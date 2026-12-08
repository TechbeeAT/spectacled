import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.baselineprofile)
}

// Release signing values come from environment variables (CI) or, locally, from the
// git-ignored local.properties. Surrounding quotes are optional in local.properties.
val localProperties = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText.orNull?.let { load(it.reader()) }
}
fun signingValue(key: String): String? =
    (providers.environmentVariable(key).orNull ?: localProperties.getProperty(key))
        ?.trim()?.removeSurrounding("\"")

android {
    namespace = "at.techbee.spectacled.journals"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "at.techbee.spectacled.journals"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = libs.versions.appBuildNumber.get().toInt()
        versionName = libs.versions.appVersionString.get()
    }
    // The dependency metadata block is encrypted with Google's key; F-Droid rejects APKs
    // that carry it. Play still gets it through the bundle.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    signingConfigs {
        // Only with a keystore (CI or local.properties). Without one, e.g. on F-Droid's
        // build server, the release build is left unsigned instead of failing.
        signingValue("ANDROID_KEYSTORE")?.let { keystore ->
            create("spectacled") {
                storeFile = file(keystore)
                storePassword = signingValue("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = signingValue("ANDROID_KEY_ALIAS_JOURNALS")
                keyPassword = signingValue("ANDROID_KEY_PASSWORD_JOURNALS")
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true // Removes unused resources
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("spectacled")
            // Packs native debug symbols of the bundled .so libraries into the AAB, so
            // Play can symbolicate native crashes and ANRs without a separate upload.
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

// Profiles come from :baselineprofileJournals, see README → Baseline Profiles.
baselineProfile {
    // Uses the startup profile to put startup code in the primary DEX file.
    dexLayoutOptimization = true
}

dependencies {
    implementation(projects.composeJournalsApp)
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(projects.baselineprofileJournals)
    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)

    implementation(libs.koin.core)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.koin.compose.viewmodel.navigation)

    implementation(libs.napier)
}
