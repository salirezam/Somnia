plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

// On Windows, OneDrive locks files inside build/ (especially native .so libs and test-results).
// Redirect Gradle build outputs outside OneDrive into %LOCALAPPDATA%\SomniaGradleBuild.
val localAppData = System.getenv("LOCALAPPDATA")
if (!localAppData.isNullOrBlank() && rootDir.absolutePath.contains("OneDrive", ignoreCase = true)) {
    val externalBuildRoot = file(localAppData).resolve("SomniaGradleBuild")
    layout.buildDirectory.set(externalBuildRoot.resolve("root"))
    subprojects {
        layout.buildDirectory.set(externalBuildRoot.resolve(name))
    }
}
