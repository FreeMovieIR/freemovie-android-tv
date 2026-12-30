import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

fun configValue(key: String, default: String = ""): String =
    (localProps.getProperty(key) ?: System.getenv(key) ?: default)
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

android {
    namespace = "ir.freemovie.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "ir.freemovie.tv"
        minSdk = 23
        targetSdk = 34
        versionCode = 2
        versionName = "0.2.0"

        buildConfigField("String", "TMDB_API_KEY", "\"${configValue("TMDB_API_KEY")}\"")
        buildConfigField(
            "String",
            "TMDB_PROXY_BASE_URL",
            "\"${configValue("TMDB_PROXY_BASE_URL", "https://odd-disk-9903.armin-apple816467.workers.dev/")}\"",
        )
        buildConfigField(
            "String",
            "DIRECT_LINKS_BASE_URL",
            "\"${configValue("DIRECT_LINKS_BASE_URL", "https://winappserver.com/playstore/api/")}\"",
        )
        buildConfigField("String", "DIRECT_LINKS_API_KEY", "\"${configValue("DIRECT_LINKS_API_KEY")}\"")
        buildConfigField(
            "String",
            "TMDB_IMAGE_PROXY_URL",
            "\"${configValue("TMDB_IMAGE_PROXY_URL", "https://wsrv.nl/?url=image.tmdb.org/t/p/")}\"",
        )
    }

    flavorDimensions += "device"
    productFlavors {
        create("tv") {
            dimension = "device"
            applicationId = "ir.freemovie.tv"
            buildConfigField("boolean", "IS_MOBILE", "false")
            buildConfigField("String", "UPDATE_REPO", "\"FreeMovieIR/freemovie-android-tv\"")
        }
        create("mobile") {
            dimension = "device"
            applicationId = "ir.freemovie.mobile"
            buildConfigField("boolean", "IS_MOBILE", "true")
            buildConfigField("String", "UPDATE_REPO", "\"FreeMovieIR/freemovie-android\"")
        }
    }

    signingConfigs {
        val keystorePath = localProps.getProperty("MOBILE_KEYSTORE_PATH") ?: System.getenv("MOBILE_KEYSTORE_PATH")
        val keystoreFile = keystorePath?.takeIf { it.isNotBlank() }?.let { file(it) }
        if (keystoreFile != null && keystoreFile.isFile) {
            create("mobileRelease") {
                storeFile = keystoreFile
                storePassword = localProps.getProperty("MOBILE_KEYSTORE_PASSWORD") ?: System.getenv("MOBILE_KEYSTORE_PASSWORD")
                keyAlias = localProps.getProperty("MOBILE_KEY_ALIAS") ?: System.getenv("MOBILE_KEY_ALIAS")
                keyPassword = localProps.getProperty("MOBILE_KEY_PASSWORD") ?: System.getenv("MOBILE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("mobileRelease")?.let {
                signingConfig = it
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.tvprovider)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.work.runtime.ktx)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.media3.hls)
    implementation(libs.media3.dash)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
}
