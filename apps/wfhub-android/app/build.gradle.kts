plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
  id("org.jetbrains.kotlin.plugin.compose")
}

android {
  namespace = "com.wfhub.cagatayldzz"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.wfhub.cagatayldzz"
    minSdk = 26
    targetSdk = 36
    // `bash scripts/app/android.sh release` counts versionCode up on every release and writes it back here.
    versionCode = 18
    versionName = "1.0"
    // The Rust core (libwfhub_core.so) is built by `bash scripts/app/build-core.sh android` into src/main/jniLibs.
    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    // Where the live game state comes from: "legacy" (api.warframestat.us, the default) or "wfhub" (the first-party API, with the legacy
    // provider as its fallback). The rollout is opt-in: build with `WFHUB_WORLDSTATE_PROVIDER=wfhub` (or `-Pwfhub.worldstate=wfhub`);
    // rolling back is building without it. A device can be switched without a build, see `Settings.worldStateProvider`.
    val worldState = (System.getenv("WFHUB_WORLDSTATE_PROVIDER") ?: project.findProperty("wfhub.worldstate") as String? ?: "legacy").lowercase()
    require(worldState == "legacy" || worldState == "wfhub") { "WFHUB_WORLDSTATE_PROVIDER must be legacy or wfhub" }
    buildConfigField("String", "WORLDSTATE_PROVIDER", "\"$worldState\"")
  }

  signingConfigs {
    // The upload key comes from the environment (CI secrets); without it the release bundle is unsigned.
    create("release") {
      System.getenv("ANDROID_KEYSTORE_FILE")?.let { path ->
        storeFile = file(path)
        storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
        keyAlias = System.getenv("ANDROID_KEY_ALIAS")
        keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
      }
    }
  }

  buildTypes {
    // Debug builds always use Google's test ads. Release builds read the real AdMob IDs of the Android app from the
    // environment (CI secrets); without them they fall back to the test IDs, so no real ad unit is ever used by mistake.
    val testAppId = "ca-app-pub-3940256099942544~3347511713"
    val testBanner = "ca-app-pub-3940256099942544/9214589741"
    debug {
      manifestPlaceholders["admobAppId"] = testAppId
      buildConfigField("String", "ADMOB_BANNER_ID", "\"$testBanner\"")
    }
    release {
      manifestPlaceholders["admobAppId"] = System.getenv("WFHUB_ADMOB_APP_ID") ?: testAppId
      buildConfigField("String", "ADMOB_BANNER_ID", "\"${System.getenv("WFHUB_ADMOB_BANNER_ID") ?: testBanner}\"")
      signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

  sourceSets {
    // UniFFI's Kotlin bindings of the Rust core (made by scripts/app/build-core.sh).
    getByName("main").java.srcDir("src/main/generated")
  }
  packaging {
    jniLibs.useLegacyPackaging = false
    resources.excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1")
  }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
  implementation(platform("androidx.compose:compose-bom:2025.10.01"))
  implementation("androidx.core:core-ktx:1.17.0")
  implementation("androidx.activity:activity-compose:1.11.0")
  // play-services-basement (via play-services-ads) pulls in fragment 1.1.0, which Play Console flags as outdated; pin a newer one.
  implementation("androidx.fragment:fragment:1.8.9")
  implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
  implementation("androidx.navigation:navigation-compose:2.9.5")
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.foundation:foundation")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
  implementation("io.coil-kt.coil3:coil-compose:3.3.0")
  implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")
  // UniFFI's Kotlin bindings talk to the Rust library through JNA.
  implementation("com.android.billingclient:billing:9.2.1")
  implementation("com.google.android.gms:play-services-ads:25.5.0")
  implementation("com.google.android.ump:user-messaging-platform:4.0.0")
  implementation("net.java.dev.jna:jna:5.19.1@aar")

  debugImplementation("androidx.compose.ui:ui-tooling")
  testImplementation("junit:junit:4.13.2")
}
