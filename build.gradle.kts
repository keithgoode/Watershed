// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.compose.compiler) apply false
  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.kotlin.serialization) apply false
}

// Keep Gradle build intermediates outside OneDrive on Windows to prevent sync file locks
if (System.getProperty("os.name").lowercase().contains("win")) {
  val externalBuildRoot = file("${System.getProperty("java.io.tmpdir")}/watershed-android-build")
  layout.buildDirectory.set(externalBuildRoot.resolve("root"))
  subprojects {
    layout.buildDirectory.set(externalBuildRoot.resolve(name))
  }
}
