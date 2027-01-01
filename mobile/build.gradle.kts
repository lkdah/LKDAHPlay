plugins {
    alias(libs.plugins.android.application)
}

// Optional local-only accessory identity. Public source builds stay identity-free.
// A car-test APK needs DIPLAY_AUTH_ASSETS_DIR pointing at offline-mfi/{identity.pk8,certificate.p7b}.
val localAuthenticationAssets = providers.environmentVariable("DIPLAY_AUTH_ASSETS_DIR")
    .orNull?.let { file(it).canonicalFile }
val bundledAuthenticationAssets = file("src/main/auth-assets")
val authenticationAssets = localAuthenticationAssets
    ?: bundledAuthenticationAssets.takeIf { it.resolve("offline-mfi/identity.pk8").isFile }

android {
    namespace = "com.shilapi.xcertplay"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.lkdah.lkdahplay"
        minSdk = 19
        targetSdk = 19
        versionCode = 2
        versionName = "0.1.1-cs11"
        multiDexEnabled = true
        // CS11 only: the head unit is 32-bit armv7 and the bundled libopus ships armeabi-v7a.
        ndk { abiFilters += "armeabi-v7a" }
    }

    authenticationAssets?.let { sourceSets.getByName("main").assets.srcDir(it) }

    signingConfigs {
        create("release") {
            storeFile = file(
                providers.environmentVariable("ANDROID_KEYSTORE_PATH")
                    .getOrElse("missing-release-keystore.jks"),
            )
            storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").getOrElse("")
            keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").getOrElse("")
            keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").getOrElse("")
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
        release {
            optimization {
                enable = false
            }
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }

    // CS11: NewApi blocks the build; the remaining checks are meaningless with targetSdk 19.
    lint {
        abortOnError = true
        disable += listOf(
            "UnsafeOptInUsageError", "UnsafeOptInUsageWarning",
            "MissingPermission", "ExpiredTargetSdkVersion", "ForegroundServiceType",
            "StringFormatMatches", "StringFormatInvalid", "RestrictedApi",
            "SuspiciousIndentation", "PropertyEscape", "MissingTranslation",
        )
    }
}

dependencies {
    implementation(project(":common"))
    implementation(project(":shared"))
    implementation(libs.androidx.activity)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.multidex)
    coreLibraryDesugaring(libs.desugarJdkLibs)
}

val credentialAssets = files(android.sourceSets.flatMap { source ->
    source.assets.directories.map { directory ->
        fileTree(directory) {
            include("**/offline-mfi/**", "**/*.pk8", "**/*.p7b", "**/*.key",
                "**/*.pem", "**/*.p12", "**/*.pfx", "**/*.jks", "**/*.keystore")
        }
    }
})
val rejectBundledCredentials by tasks.registering {
    group = "verification"
    description = "Reject unexpected credential files in APK assets."
    val filesToCheck = credentialAssets
    val allowed = authenticationAssets?.let { dir ->
        listOf("identity.pk8", "certificate.p7b").map { dir.resolve("offline-mfi/$it").canonicalFile }.toSet()
    } ?: emptySet()
    inputs.files(filesToCheck)
    doLast {
        if (authenticationAssets != null) {
            check(allowed.all { it.isFile }) { "CarPlay authentication assets are incomplete" }
        }
        val unexpected = filesToCheck.files.filter { it.canonicalFile !in allowed }
        check(unexpected.isEmpty()) { "Unexpected credential files in APK assets" }
    }
}
tasks.named("preBuild") { dependsOn(rejectBundledCredentials) }

val verifyStandaloneAuthentication by tasks.registering {
    group = "verification"
    description = "Require the explicit runtime authentication input for a standalone car-test APK."
    val directory = authenticationAssets
    doLast {
        check(directory != null) {
            "Standalone car builds require DIPLAY_AUTH_ASSETS_DIR; assembleDebug alone is source-only."
        }
        check(listOf("identity.pk8", "certificate.p7b").all {
            directory.resolve("offline-mfi/$it").let { file -> file.isFile && file.length() > 0 }
        }) { "Standalone CarPlay authentication files are missing or empty" }
    }
}
tasks.register("assembleStandaloneDebug") {
    group = "build"
    description = "Build a standalone car-test APK with explicitly provisioned authentication."
    dependsOn(verifyStandaloneAuthentication, "assembleDebug")
}
