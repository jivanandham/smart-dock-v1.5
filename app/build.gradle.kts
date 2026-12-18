import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.hilt)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    // Brand: set brand.appId / brand.appName in gradle.properties.
    applicationId = (project.findProperty("brand.appId") as String?) ?: "com.aistudio.smartdock.pxl6a"
    resValue("string", "app_name", (project.findProperty("brand.appName") as String?) ?: "Smart Dock")
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Gemini key: anything in BuildConfig can be read out of the APK, so release builds get an
  // empty key unless -Pgemini.shipKeyInRelease=true is passed knowingly. Debug builds read it
  // from .env as before. A server-side proxy is the safe way to use Gemini in production.
  val geminiKey: String = rootProject.file(".env").takeIf { it.exists() }?.readLines()
    ?.firstOrNull { it.trim().startsWith("GEMINI_API_KEY=") }
    ?.substringAfter("=")?.trim()?.trim('"')
    ?.takeIf { it.isNotBlank() && it != "MY_GEMINI_API_KEY" }
    .orEmpty()
  val shipGeminiInRelease = (project.findProperty("gemini.shipKeyInRelease") as String?).toBoolean()

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  // Your own release key: copy keystore.properties.example to keystore.properties (never commit it).
  val ownKeystoreFile = rootProject.file("keystore.properties")
  val ownKeystore = Properties().apply {
    if (ownKeystoreFile.exists()) ownKeystoreFile.inputStream().use { load(it) }
  }

  signingConfigs {
    if (ownKeystoreFile.exists()) {
      create("own") {
        storeFile = rootProject.file(ownKeystore.getProperty("storeFile"))
        storePassword = ownKeystore.getProperty("storePassword")
        keyAlias = ownKeystore.getProperty("keyAlias")
        keyPassword = ownKeystore.getProperty("keyPassword")
      }
    }
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      buildConfigField("String", "GEMINI_API_KEY", "\"${if (shipGeminiInRelease) geminiKey else ""}\"")
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
      // Uses your own upload key when keystore.properties is present.
      if (ownKeystoreFile.exists()) signingConfig = signingConfigs.getByName("own")
    }
    debug {
      buildConfigField("String", "GEMINI_API_KEY", "\"$geminiKey\"")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
    resValues = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      // Forward visual-harness switches: ./gradlew :app:testDebugUnitTest -PcatClips=true
      all { test ->
        listOf("catClips", "catClipActivities").forEach { key ->
          providers.gradleProperty(key).orNull?.let { test.systemProperty(key, it) }
        }
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = if (rootProject.file(".env").exists()) ".env" else ".env.example"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  // Handled below so release builds don't embed it.
  ignoreList.add("GEMINI_API_KEY")
}

// Room writes each schema version to app/schemas so migrations can be tested and reviewed.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.health.connect)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // Google Play Billing (Premium subscriptions and lifetime purchase)
  implementation("com.android.billingclient:billing-ktx:7.1.1")
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.mockwebserver)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  implementation(libs.hilt.android)
  implementation(libs.androidx.hilt.work)
  implementation(libs.androidx.work.runtime)
  testImplementation(libs.androidx.work.testing)
  testImplementation(libs.hilt.android.testing)
  "ksp"(libs.hilt.compiler)
  "ksp"(libs.androidx.hilt.compiler)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
