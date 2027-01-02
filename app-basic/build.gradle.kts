import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "lab.idrive.basic"
    compileSdk = libs.versions.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.compileSdkMinor.get().toInt()

    defaultConfig {
        applicationId = "lab.idrive.basic"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 122
        versionName = "0.6.2k"
        val exposeFieldProfiles = (project.findProperty("basicFieldProfiles") as String?) != "false"
        buildConfigField("Boolean", "EXPOSE_FIELD_TEST_PROFILES", exposeFieldProfiles.toString())
    }
    buildFeatures {
        compose = true
        buildConfig = true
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
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    packaging.resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    testOptions.unitTests.isIncludeAndroidResources = true
    lint {
        abortOnError = true
        enable += setOf("HardcodedText", "SetTextI18n", "MissingTranslation")
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":feature-cds"))
    implementation(project(":feature-rhmi"))
    implementation(project(":idrive-runtime"))
    implementation(project(":capture"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    debugImplementation(libs.jsch)
    debugImplementation(libs.androidx.security.crypto)
    testImplementation(libs.junit.jupiter)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("junit:junit:4.13.2")
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.11.4")
    // Real org.json for unit tests (Android SDK stubs JSONObject as not mocked).
    testImplementation("org.json:json:20240303")
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.maplibre.android)
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }

val copyBundledSasAppAsset = tasks.register<Copy>("copyBundledSasAppAsset") {
    val bundled = layout.projectDirectory.file("src/main/assets/secrets/sas-app.p7b")
    val src = file("${System.getProperty("user.home")}/idrive-lab/dist/sas-app.p7b")
    onlyIf { !bundled.asFile.isFile && src.isFile }
    from(src.parentFile) {
        include(src.name)
    }
    into(layout.projectDirectory.dir("src/main/assets/secrets"))
}

tasks.named("preBuild").configure {
    dependsOn(copyBundledSasAppAsset)
}

val basicDistDir = file("${System.getProperty("user.home")}/idrive-lab/dist")

tasks.register<Exec>("syncBasicRhmiDist") {
    group = "distribution"
    description = "Copy docs/basic/assets/basic-rhmi to ~/idrive-lab/dist/basic-rhmi for SFTP sync"
    workingDir = rootProject.layout.projectDirectory.asFile
    commandLine("bash", "scripts/sync-basic-rhmi-dist.sh")
}

tasks.register<Copy>("publishBasicDist") {
    dependsOn("assembleDebug", "syncBasicRhmiDist")
    val exposeFieldProfiles = (project.findProperty("basicFieldProfiles") as String?) == "true"
    val distApkName = if (exposeFieldProfiles) "iDriveBasic-debug-8profiles.apk" else "iDriveBasic-debug.apk"
    from(layout.buildDirectory.file("outputs/apk/debug/app-basic-debug.apk")) {
        rename { distApkName }
    }
    into(basicDistDir)
    doLast {
        val apk = File(basicDistDir, distApkName)
        val versionLine =
            "${android.defaultConfig.versionName} (${android.defaultConfig.versionCode})"
        val extra = if (exposeFieldProfiles) " exposeFieldProfiles=true\n" else "\n"
        File(basicDistDir, "iDriveBasic-debug.version.txt").writeText("$versionLine$extra")
        logger.lifecycle(
            "Published Basic to ${basicDistDir.absolutePath} — $versionLine, ${apk.length()} bytes",
        )
    }
}

// Isolate the CLI tools from AGP's embedded Kotlin compiler.
val styleCli by configurations.creating
val analysisCli by configurations.creating
dependencies {
    styleCli("com.pinterest.ktlint:ktlint-cli:1.7.1")
    analysisCli("io.gitlab.arturbosch.detekt:detekt-cli:1.23.8")
}
val ktlintCheck by tasks.registering(JavaExec::class) {
    group = "verification"
    classpath = styleCli
    mainClass.set("com.pinterest.ktlint.Main")
    args("src/**/*.kt")
}
val detekt by tasks.registering(JavaExec::class) {
    group = "verification"
    classpath = analysisCli
    mainClass.set("io.gitlab.arturbosch.detekt.cli.Main")
    args("--input", "src", "--config", "detekt.yml")
}
tasks.named("check") { dependsOn(ktlintCheck, detekt) }
