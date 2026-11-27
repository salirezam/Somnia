plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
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
