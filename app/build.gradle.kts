import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.lumacut.vdkrqp"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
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
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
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
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Mirror google-services.json into generated assets (when present) as a defensive runtime fallback
// if StringResourceValueReader fails to resolve google_app_id on certain OEM/split APK environments.
abstract class CopyFirebaseFallbackAssetTask : DefaultTask() {
  @get:InputFile
  @get:Optional
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val googleServicesFile: RegularFileProperty

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  fun copyConfig() {
    val outDir = outputDir.get().asFile
    outDir.mkdirs()
    val src = googleServicesFile.orNull?.asFile
    val dst = File(outDir, "firebase_client_config.json")
    if (src != null && src.exists()) {
      src.copyTo(dst, overwrite = true)
    } else if (dst.exists()) {
      dst.delete()
    }
  }
}

// Generates a fallback default_web_client_id string resource ONLY when app/google-services.json
// is absent (e.g. CI/GitHub Actions builds without the secret) or lacks a web OAuth client
// (client_type == 3) for this applicationId. When google-services.json is present and valid,
// no XML is written so the Google Services plugin's real default_web_client_id is never shadowed.
abstract class GenerateFirebaseFallbackResTask : DefaultTask() {
  @get:InputFile
  @get:Optional
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val googleServicesFile: RegularFileProperty

  @get:Input
  abstract val targetPackageName: Property<String>

  @get:Input
  @get:Optional
  abstract val fallbackWebClientId: Property<String>

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  fun generateFallbackRes() {
    val outDir = outputDir.get().asFile
    val valuesDir = File(outDir, "values")
    val fallbackFile = File(valuesDir, "firebase_fallback_strings.xml")

    val src = googleServicesFile.orNull?.asFile
    val pkg = targetPackageName.get()
    val hasGoogleServicesWebClient = src != null && src.exists() && run {
      val content = src.readText()
      val clientSections = content.split("\"client_info\"")
      val matchingSection = clientSections.firstOrNull { it.contains("\"$pkg\"") }
      matchingSection != null && Regex("\"client_type\"\\s*:\\s*3").containsMatchIn(matchingSection)
    }

    if (hasGoogleServicesWebClient) {
      if (fallbackFile.exists()) fallbackFile.delete()
    } else {
      valuesDir.mkdirs()
      val rawId = fallbackWebClientId.orNull?.trim().orEmpty()
      val escapedId = rawId
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "\\'")
      fallbackFile.writeText(
        """
        <?xml version="1.0" encoding="utf-8"?>
        <resources>
            <string name="default_web_client_id" translatable="false">$escapedId</string>
        </resources>
        """.trimIndent() + "\n"
      )
    }
  }
}

androidComponents {
  onVariants { variant ->
    val gsFile = layout.projectDirectory.file("google-services.json")
    val capName = variant.name.replaceFirstChar { it.uppercase() }

    val assetTaskProvider = tasks.register<CopyFirebaseFallbackAssetTask>(
      "copy${capName}FirebaseFallbackAsset"
    ) {
      if (gsFile.asFile.exists()) {
        googleServicesFile.set(gsFile)
      }
    }
    variant.sources.assets?.addGeneratedSourceDirectory(
      assetTaskProvider,
      CopyFirebaseFallbackAssetTask::outputDir
    )

    val resTaskProvider = tasks.register<GenerateFirebaseFallbackResTask>(
      "generate${capName}FirebaseFallbackRes"
    ) {
      if (gsFile.asFile.exists()) {
        googleServicesFile.set(gsFile)
      }
      targetPackageName.set(variant.applicationId)
      fallbackWebClientId.set(
        providers.environmentVariable("GOOGLE_WEB_CLIENT_ID")
          .orElse(providers.gradleProperty("GOOGLE_WEB_CLIENT_ID"))
          .orElse("")
      )
    }
    variant.sources.res?.addGeneratedSourceDirectory(
      resTaskProvider,
      GenerateFirebaseFallbackResTask::outputDir
    )
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(project(":shared"))
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.video)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.media3.effect)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.transformer)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Firebase Auth and Google Sign-In via Credential Manager:
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.mlkit.segmentation.selfie)
  implementation(libs.ffmpeg.kit.min)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
