plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.caretta.proje"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.caretta.proje"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        // AGP 9'da varsayilan olarak KAPALI - BuildConfig.BASE_URL uretilebilmesi
        // icin acmamiz gerekiyor.
        buildConfig = true
    }

    buildTypes {
        debug {
            // Sadece emulator + "adb reverse" ile calisan gelistirme adresi.
            buildConfigField("String", "BASE_URL", "\"http://127.0.0.1:8080/\"")
        }
        release {
            // BILINCLI PLACEHOLDER: gercek sunucuya gecmeden once DEGISTIRILMELI.
            // Bu adres su an gecerli bir URL formati tasir (Retrofit.baseUrl() derleme/
            // calisma anida patlamaz) ama gercekte var olan bir sunucuya isaret etmez.
            buildConfigField("String", "BASE_URL", "\"https://DEGISTIR-gercek-sunucu-adresi/\"")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    // Ag katmani: Retrofit + Gson (JSON <-> Java nesnesi cevirisi) + OkHttp istek loglama
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)

    // Token'i sifreli sekilde saklamak icin (EncryptedSharedPreferences)
    implementation(libs.androidx.security.crypto)

    // Yuva kaydi ekraninda "Konumumu Al" butonu icin (FusedLocationProviderClient)
    implementation(libs.play.services.location)

    // Harita ekraninda yuva kayitlarini gostermek icin (API anahtari GEREKTIRMEZ,
    // OpenStreetMap tile'lari kullanir).
    implementation(libs.osmdroid.android)
}
