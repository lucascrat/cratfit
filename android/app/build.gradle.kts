import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// URL da API: pode ser sobrescrita em android/local.properties (api.baseUrl=...), que nao vai pro git.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val apiBaseUrl: String = localProps.getProperty("api.baseUrl") ?: "https://fitcrat-api.appbr.pro/api/v1/"
// Chave do Google Maps: só em android/local.properties (maps.apiKey=...), nunca no código nem no git.
val mapsApiKey: String = localProps.getProperty("maps.apiKey") ?: ""
// Client ID do tipo Web (nao e segredo) usado como serverClientId no login com Google: android/local.properties (google.webClientId=...).
val googleWebClientId: String = localProps.getProperty("google.webClientId") ?: ""
// AdMob (IDs publicos, nao sao segredos). A versao de loja (release) usa os blocos reais; a de teste (debug) usa
// os blocos de TESTE do Google: ver ou tocar nos proprios anuncios reais pode suspender a conta do AdMob.
val admobAppId = "ca-app-pub-6105194579101073~2420161964"
val admobReal = mapOf(
    "BANNER" to "ca-app-pub-6105194579101073/7335933950",
    "INTERSTITIAL" to "ca-app-pub-6105194579101073/4813556867",
    "REWARDED_INTERSTITIAL" to "ca-app-pub-6105194579101073/7978418432", // 3 moedas
    "REWARDED" to "ca-app-pub-6105194579101073/4511138683",              // 5 moedas
    "NATIVE" to "ca-app-pub-6105194579101073/8621095460",
)
val admobTest = mapOf(
    "BANNER" to "ca-app-pub-3940256099942544/9214589741",
    "INTERSTITIAL" to "ca-app-pub-3940256099942544/1033173712",
    "REWARDED_INTERSTITIAL" to "ca-app-pub-3940256099942544/5354046379",
    "REWARDED" to "ca-app-pub-3940256099942544/5224354917",
    "NATIVE" to "ca-app-pub-3940256099942544/2247696110",
)
// Assinatura do Google Play (id do produto criado no Play Console)
val premiumProductId: String = localProps.getProperty("billing.premiumId") ?: "fitcrat_premium"

// Chave de publicacao (android/keystore.properties, criada por android/criar-chave.ps1; nunca vai pro git).
val keyProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.reader(Charsets.UTF_8).use { load(it) }
}

android {
    namespace = "com.fitcrat.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fitcrat.app"
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 2
        versionName = "1.0.0"
        buildConfigField("boolean", "ADS_ENABLED", "true")
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("boolean", "MAPS_ENABLED", mapsApiKey.isNotBlank().toString())
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        manifestPlaceholders["ADMOB_APP_ID"] = admobAppId
        buildConfigField("String", "PREMIUM_PRODUCT_ID", "\"$premiumProductId\"")
    }

    signingConfigs {
        if (keyProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = rootProject.file(keyProps.getProperty("storeFile"))
                storePassword = keyProps.getProperty("storePassword")
                keyAlias = keyProps.getProperty("keyAlias")
                keyPassword = keyProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            admobTest.forEach { (k, v) -> buildConfigField("String", "ADMOB_${k}_ID", "\"$v\"") }
        }
        release {
            admobReal.forEach { (k, v) -> buildConfigField("String", "ADMOB_${k}_ID", "\"$v\"") }
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("com.google.android.gms:play-services-maps:19.0.0")
    implementation("com.google.maps.android:maps-compose:6.2.1")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    implementation("com.android.billingclient:billing-ktx:8.0.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
}
