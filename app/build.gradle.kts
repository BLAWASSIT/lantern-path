plugins {
    id("com.android.application")
}

// Google's public AdMob TEST ids. Debug builds always use them; release builds use your
// real ids from gradle properties / CI secrets (ADMOB_APP_ID, ADMOB_INTERSTITIAL_ID,
// ADMOB_REWARDED_ID) and fall back to these test ids if they are not set.
val testIds = mapOf(
    "ADMOB_APP_ID" to "ca-app-pub-3940256099942544~3347511713",
    "ADMOB_INTERSTITIAL_ID" to "ca-app-pub-3940256099942544/1033173712",
    "ADMOB_REWARDED_ID" to "ca-app-pub-3940256099942544/5224354917",
)
fun realId(key: String): String =
    (project.findProperty(key) as String?)?.takeIf { it.isNotBlank() } ?: testIds.getValue(key)

// Release signing comes from environment variables (set as GitHub secrets in CI).
val keystorePath: String? = System.getenv("LP_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.lanternpath.game"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lanternpath.game"
        minSdk = 26
        targetSdk = 36
        versionCode = System.getenv("LP_VERSION_CODE")?.takeIf { it.isNotBlank() }?.toInt() ?: 1
        versionName = "1.0.0"

    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("LP_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("LP_KEY_ALIAS")
                keyPassword = System.getenv("LP_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = testIds.getValue("ADMOB_APP_ID")
            buildConfigField("String", "INTERSTITIAL_ID", "\"${testIds.getValue("ADMOB_INTERSTITIAL_ID")}\"")
            buildConfigField("String", "REWARDED_ID", "\"${testIds.getValue("ADMOB_REWARDED_ID")}\"")
        }
        release {
            manifestPlaceholders["admobAppId"] = realId("ADMOB_APP_ID")
            buildConfigField("String", "INTERSTITIAL_ID", "\"${realId("ADMOB_INTERSTITIAL_ID")}\"")
            buildConfigField("String", "REWARDED_ID", "\"${realId("ADMOB_REWARDED_ID")}\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
    implementation("com.android.billingclient:billing:9.2.1")
    testImplementation("junit:junit:4.13.2")
}

configurations.configureEach {
    // The Next-Gen ads SDK replaces the legacy one; never pull both in.
    exclude(group = "com.google.android.gms", module = "play-services-ads")
    exclude(group = "com.google.android.gms", module = "play-services-ads-lite")
}
