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
    ?: file("local.properties").takeIf { it.exists() }
        ?.readLines()
        ?.firstOrNull { it.startsWith("sdk.dir=") }
        ?.substringAfter("sdk.dir=")
        ?.trim()
if (sdkDir != null && file(sdkDir).isDirectory) {
    include(":app")
} else {
    logger.warn("Android SDK not found. :app is skipped so the JVM modules can still be tested.")
}
