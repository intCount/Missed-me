import java.util.Properties

plugins {
    id("com.android.application")
}

// Google's public test ids: https://developers.google.com/admob/android/next-gen/test-ads
val testAds = mapOf(
    "appId" to "ca-app-pub-3940256099942544~3347511713",
    "banner" to "ca-app-pub-3940256099942544/9214589741",
    "interstitial" to "ca-app-pub-3940256099942544/1033173712",
    "rewarded" to "ca-app-pub-3940256099942544/5224354917",
)
val realAds = testAds.keys.associateWith { providers.gradleProperty("admob.$it").getOrElse("").trim() }

val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) }
}

android {
    namespace = "com.intcount.missedme"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.intcount.missedme"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        fun com.android.build.api.dsl.ApplicationBuildType.useAds(ids: Map<String, String>) {
            manifestPlaceholders["admobAppId"] = ids.getValue("appId")
            buildConfigField("String", "ADMOB_APP_ID", "\"${ids["appId"]}\"")
            buildConfigField("String", "AD_BANNER", "\"${ids["banner"]}\"")
            buildConfigField("String", "AD_INTERSTITIAL", "\"${ids["interstitial"]}\"")
            buildConfigField("String", "AD_REWARDED", "\"${ids["rewarded"]}\"")
        }
        debug {
            useAds(testAds)
        }
        release {
            useAds(realAds)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// A release without real ids would earn nothing, so refuse to build one.
val missingAds = realAds.filterValues { it.isEmpty() }.keys.map { "admob.$it" }
val checkAdIds = tasks.register("checkAdIds") {
    val missing = missingAds
    doLast {
        check(missing.isEmpty()) { "Set $missing in gradle.properties before building a release." }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkAdIds) }

dependencies {
    implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
    testImplementation("junit:junit:4.13.2")
}
