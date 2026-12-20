import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.google.gms.google.services)
    alias(libs.plugins.google.firebase.crashlytics)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.config)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.inappmessaging.display)
    implementation(projects.shared)

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    implementation(libs.play.services.ads.api)
    debugImplementation(libs.compose.uiTooling)
    implementation(libs.play.app.update)
    implementation(libs.play.app.update.ktx)

    implementation(libs.play.review)
    implementation(libs.play.review.ktx)
}

android {
    namespace = "ai.achaialabs.helios"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "ai.achaialabs.helios"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 17
        versionName = "2.0.0"

        val localProperties = Properties()
        val localFile = rootProject.file("local.properties")

        if (localFile.exists()) {
            localProperties.load(localFile.inputStream())
        }

        manifestPlaceholders["ADMOB_APP_ID"] =
            localProperties.getProperty("ADMOB_APP_ID") ?: ""
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // Release signing from keystore.properties (git-ignored, never committed):
    //   storeFile=D:/keystore/HeliosAppKey
    //   storePassword=...
    //   keyAlias=key0
    //   keyPassword=...
    // Without the file, release builds are unsigned (Android Studio's wizard still works).
    val keystoreFile = rootProject.file("keystore.properties")
    val signingProps = Properties().apply {
        if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) }
    }
    val releaseSigning = if (!signingProps.getProperty("storePassword").isNullOrBlank()) {
        val props = signingProps
        signingConfigs.create("release") {
            storeFile = file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    } else null

    buildTypes {
        getByName("release") {
            releaseSigning?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile(
                    "proguard-android-optimize.txt"
                ),
                "proguard-rules.pro"
            )
        }

    }
    // Extra APKs for direct sharing: arm64 only (most phones, ~half the size) plus a
    // universal one. Only with -PabiSplits, because AGP can't build the Play AAB with
    // splits on (Play splits the AAB by device itself):
    //   ./gradlew :androidApp:assembleRelease -PabiSplits
    splits {
        abi {
            isEnable = project.hasProperty("abiSplits")
            reset()
            include("arm64-v8a")
            isUniversalApk = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}