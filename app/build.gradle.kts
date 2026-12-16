plugins {
    id("com.android.application")
}

// Verze aplikace: na GitHubu se bere číslo sestavení, lokálně 1.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "cz.vlacek.cteci"
    compileSdk = 35

    defaultConfig {
        applicationId = "cz.vlacek.cteci"
        minSdk = 24
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.$buildNumber"
    }

    signingConfigs {
        // Stálý podpisový klíč ze secrets GitHubu, aby šly nové verze instalovat
        // přes starou a zůstal uložený pokrok. Bez něj se podepíše ladicím klíčem.
        val ks = System.getenv("SIGNING_KEYSTORE_PATH")
        if (ks != null && file(ks).exists()) {
            create("stable") {
                storeFile = file(ks)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("stable") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.core:core:1.13.1")
}
