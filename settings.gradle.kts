pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "iDriveLab"
include(
    ":protocol",
    ":domain",
    ":session",
    ":capture",
)

val sdkDir = System.getenv("ANDROID_HOME")
    ?: System.getenv("ANDROID_SDK_ROOT")
    ?: file("local.properties").takeIf { it.exists() }?.inputStream()?.use { input ->
        java.util.Properties().apply { load(input) }.getProperty("sdk.dir")
    }
if (sdkDir != null && file(sdkDir).isDirectory) {
    include(":app", ":idrive-auth-sas", ":idrive-runtime", ":feature-cds", ":feature-rhmi", ":app-basic", ":app-demo")
} else {
    logger.warn("Android SDK not found. Android modules skipped; JVM modules remain available.")
}
