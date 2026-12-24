import java.util.Properties

plugins {
    id("com.android.application")
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "io.github.skeaner.flipclock.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.skeaner.flipclock.tv"
        minSdk = 21
        targetSdk = 35
        versionCode = 4
        versionName = "1.0.6"
    }

    signingConfigs {
        create("release") {
            val storePwd = localProperties.getProperty("sign.Password", "")
            storeFile = rootProject.file("sign.jks")
            storePassword = storePwd
            keyAlias = "flipclock"
            keyPassword = storePwd
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
