import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose)
}

android {
    namespace = "lab.idrive.console"
    compileSdk = libs.versions.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.compileSdkMinor.get().toInt()

    defaultConfig {
        applicationId = "lab.idrive.console"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 62
        versionName = "0.4.10"
    }

    val labKeystore = file("${System.getProperty("user.home")}/.idrivelab/debug.keystore")
    if (labKeystore.isFile) {
        signingConfigs {
            getByName("debug") {
                storeFile = labKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        disable += "InvalidPackage"
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}

val copyBundledSasAppAsset = tasks.register<Copy>("copyBundledSasAppAsset") {
    val src = file("${System.getProperty("user.home")}/idrive-lab/dist/sas-app.p7b")
    onlyIf { src.isFile }
    from(src.parentFile) {
        include(src.name)
    }
    into(layout.projectDirectory.dir("src/main/assets/secrets"))
}

tasks.named("preBuild").configure {
    dependsOn(copyBundledSasAppAsset)
}

val distDir = file("${System.getProperty("user.home")}/idrive-lab/dist")

tasks.register<Copy>("publishLabDist") {
    dependsOn("assembleDebug")
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk")) {
        rename { "iDriveLab-debug.apk" }
    }
    from(rootProject.layout.projectDirectory.file("docs/examples/probe-f20-lab.json"))
    from(rootProject.layout.projectDirectory.file("docs/examples/cds-property-catalog.json"))
    into(distDir)
    doLast {
        val apk = File(distDir, "iDriveLab-debug.apk")
        val versionLine =
            "${android.defaultConfig.versionName} (${android.defaultConfig.versionCode})"
        File(distDir, "iDriveLab-debug.version.txt").writeText("$versionLine\n")
        File(distDir, "VERSION.txt").writeText("iDriveLab-debug.apk $versionLine\n")
        logger.lifecycle(
            "Published to ${distDir.absolutePath} — $versionLine, ${apk.length()} bytes",
        )
    }
}

dependencies {
    implementation(project(":capture"))
    implementation(project(":idrive-runtime"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.jsch)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.bouncycastle.bcmail)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
