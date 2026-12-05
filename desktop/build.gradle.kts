import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.jetbrains.compose)
  alias(libs.plugins.kotlin.compose)
}

java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
  jvmToolchain(21)
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
  }
}

dependencies {
  implementation(project(":shared"))
  implementation(compose.desktop.currentOs)
  implementation(compose.material3)
  implementation(compose.materialIconsExtended)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.swing)
  testImplementation(libs.junit)
}

compose.desktop {
  application {
    mainClass = "com.lumacut.desktop.MainKt"

    nativeDistributions {
      targetFormats(TargetFormat.Exe, TargetFormat.Msi)
      packageName = "LumaCut"
      packageVersion = "1.0.0"
      description = "LumaCut Studio — Multi-Track Video Editor for Windows"
      copyright = "© 2026 LumaCut Studio"
      vendor = "LumaCut Studio"

      // Bundled platform resources (e.g., ffmpeg.exe & ffprobe.exe packaged by CI on Windows)
      appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))

      modules(
        "java.desktop",
        "java.logging",
        "java.naming",
        "java.net.http",
        "java.prefs",
        "jdk.crypto.ec",
        "jdk.httpserver",
        "jdk.unsupported"
      )

      windows {
        menu = true
        menuGroup = "LumaCut"
        shortcut = true
        dirChooser = true
        perUserInstall = true
        upgradeUuid = "9f41b5a2-4a2b-47d6-9c2d-8851d7f2a101"
        val ico = project.file("src/main/resources/lumacut.ico")
        if (ico.exists()) {
          iconFile.set(ico)
        }
      }
    }
  }
}
