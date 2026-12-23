// Build facts that are easy to lose and expensive to rediscover:
//
// - Release APK (debug-signed, directly installable):
//     ./gradlew --no-daemon -PallowDebugSignedRelease :HyperGreeze:assembleRelease
//     adb install -r HyperGreeze/build/outputs/apk/release/*.apk
//   Without -PallowDebugSignedRelease a real keystore in local.properties is
//   required — the guard at the bottom of this file refuses to sign a release
//   with the public debug key (anyone can sign with it and install over us).
// - A code change only counts as done after rebuilding and `adb install -r`:
//   the module hot-reloads, and the run-id changing in the log is what proves
//   the new code is the code running. Markdown-only changes need no rebuild.
// - AGP resource merging is sticky. After renaming or deleting a res directory
//   or a qualifier, clear the intermediates before rebuilding or the old names
//   keep resolving.
// - Deleting a drawable: remove the *attribute* first, then the colour. The
//   other order leaves a dangling reference and AAPT2 fails with
//   "resource color/X not found".
// - res/xml/data_extraction_rules.xml must stay explicitly declared.

import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    // nav/Route.kt's keys: the back stack is saved by serializing it.
    alias(libs.plugins.kotlin.serialization)
    // Compose compiler: must match the KGP version exactly, so it moves with it.
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

// Signing keys live outside the repository (local.properties is gitignored).
// Captured at configuration time so task actions remain Gradle 10 & Configuration Cache clean.
val localProperties = Properties().apply {
    val lpFile = rootProject.file("local.properties")
    if (lpFile.exists()) {
        lpFile.inputStream().use { load(it) }
    }
}

val hasReleaseKeystore = localProperties.getProperty("storeFile") != null
val allowDebugSignedRelease = providers.gradleProperty("allowDebugSignedRelease").isPresent

android {
    namespace = "io.github.iamqwert.hypergreeze"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = namespace
        // HyperOS 3 (and 4) devices ship Android 15 at the very least, so the
        // module targets them directly: everything below API 35 is dropped, and
        // with it the whole pre-edge-to-edge window handling path.
        minSdk = 35
        targetSdk = 37
        // Fixed (bumped by hand each release) so manager update checks never treat
        // this fork as older than upstream builds that inherit a low jgit commitCount.
        versionCode = 70
        versionName = "5.0.0"

        // HyperOS modules ship arm64 only; drop armv7a / x86 / x86_64 natives.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("config") {
                storeFile = rootProject.file(localProperties.getProperty("storeFile"))
                storePassword = localProperties.getProperty("storePassword")
                keyAlias = localProperties.getProperty("keyAlias")
                keyPassword = localProperties.getProperty("keyPassword")
                // 签名方案显式固定，不交给 AGP 推断。minSdk 35 下 v1（JAR 签名，
                // 只服务 API < 24）毫无用处；v4 只产出 adb 增量安装用的 .idsig。
                // v3 是 API 28+ 的校验方案，AGP 9.5.x 显式开启。
                // v3.2 混合后量子签名（Android 17+，EC + ML-DSA）当前 AGP DSL
                // 尚未原生暴露，当 local.properties 配置了 hybridStoreFile 时由
                // 下方 packageRelease.doLast 调用 build-tools 37+ apksigner 补签。
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = false
            }
        }
    }

    buildTypes {
        debug {
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("config")
            }
        }
        release {
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("config")
            } else if (allowDebugSignedRelease) {
                // Local/CI opt-in only: sign with the public debug keystore so the
                // APK can still be installed and inspected. Never ship this build.
                signingConfig = signingConfigs.getByName("debug")
            }
            isMinifyEnabled = true
            // Protected by res/raw/keep.xml (safe mode + explicit config/license keeps).
            isShrinkResources = true
            proguardFiles("proguard-rules.pro")
            vcsInfo.include = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += listOf("kotlin/**", "META-INF/androidx/**")
        }
    }

    lint {
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

base {
    archivesName.set("${project.name}-${android.defaultConfig.versionName}.${android.defaultConfig.versionCode}")
}

dependencies {
    // MainActivity extends ComponentActivity directly (no AppCompat / Material Views).
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Jetpack Compose + Material 3 Expressive.
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    // Miuix (compose-miuix-ui) — official miuix-glass / miuix-icons-symbol stack.
    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.material)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.squircle)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.nav)

    implementation(libs.kotlinx.serialization.json)
    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.libxposed.api)
    testImplementation(libs.org.json)
}

// Dependabot alert #20 (GHSA-xxph-c9ww-hj94 / CVE-2026-102554): AGP's Android
// Lint toolchain resolves its own `androidLintTool` configuration independently
// of root `buildscript.classpath` and still pulls guava 33.4.0-jre. Force the
// patched release here too; guava never enters the app runtime classpath or APK.
// Dependabot alert #22 (GHSA-cggx-vw4r-j93f / CVE-2026-12860): the lint
// toolchain resolves its own classpath and also carries the vulnerable
// BouncyCastle below 1.85. Force the patched set here as well.
configurations.matching { it.name == "androidLintTool" }.configureEach {
    resolutionStrategy {
        force("com.google.guava:guava:${libs.versions.guava.get()}")
        force(
            "org.bouncycastle:bcprov-jdk18on:${libs.versions.bouncycastle.get()}",
            "org.bouncycastle:bcpkix-jdk18on:${libs.versions.bouncycastle.get()}",
            "org.bouncycastle:bcutil-jdk18on:${libs.versions.bouncycastle.get()}",
        )
    }
}

// Refuse to produce a release artifact without a real keystore.
// Implemented as a standalone Action<Task> (no implicit script `this` capture)
// so Gradle Configuration Cache serializes it cleanly.
class ReleaseSigningGuardAction(
    private val hasKeystore: Boolean,
    private val allowDebug: Boolean,
) : org.gradle.api.Action<org.gradle.api.Task> {
    override fun execute(task: org.gradle.api.Task) {
        if (!hasKeystore && !allowDebug) {
            throw GradleException(
                "Release signing is not configured. Add storeFile, " +
                    "storePassword, keyAlias and keyPassword to " +
                    "local.properties; refusing to sign a release with the " +
                    "public debug key. (Pass -PallowDebugSignedRelease to " +
                    "override on purpose.)"
            )
        }
    }
}

class HybridV32SignAction(
    private val oldKsFile: File,
    private val hybridKsFile: File,
    private val classicalLineageFile: File,
    private val pqcLineageFile: File,
    private val sdkDirProp: String,
    private val javaBin: String,
    private val oldAlias: String,
    private val classicalAlias: String,
    private val pqcAlias: String,
    private val oldSp: String,
    private val oldKp: String,
    private val hybSp: String,
    private val hybKp: String,
    private val releaseApkDir: File,
) : org.gradle.api.Action<org.gradle.api.Task> {
    override fun execute(task: org.gradle.api.Task) {
        if (!hybridKsFile.exists() || !classicalLineageFile.exists() || !pqcLineageFile.exists()) {
            throw GradleException(
                "Hybrid v3.2 signing configured in local.properties, but keystore or lineage files are missing."
            )
        }
        val buildToolsDir = File(sdkDirProp, "build-tools")
        val apksignerJar = buildToolsDir.listFiles()
            ?.filter { it.isDirectory && File(it, "lib/apksigner.jar").exists() }
            ?.sortedByDescending { it.name }
            ?.map { File(it, "lib/apksigner.jar") }
            ?.firstOrNull()
            ?: throw GradleException("apksigner.jar not found under $buildToolsDir")

        val apks = releaseApkDir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") }.orEmpty()
        if (apks.isEmpty()) {
            throw GradleException("No release APK found in $releaseApkDir for v3.2 hybrid signing.")
        }
        apks.forEach { apk ->
            val pb = ProcessBuilder(
                javaBin,
                "--enable-native-access=ALL-UNNAMED",
                "-jar", apksignerJar.absolutePath,
                "sign",
                "--v1-signing-enabled", "false",
                "--v2-signing-enabled", "true",
                "--v3-signing-enabled", "true",
                "--v4-signing-enabled", "false",
                "--ks", oldKsFile.absolutePath,
                "--ks-key-alias", oldAlias,
                "--ks-pass", "env:HG_OLD_SP",
                "--key-pass", "env:HG_OLD_KP",
                "--next-signer",
                "--ks", hybridKsFile.absolutePath,
                "--ks-key-alias", classicalAlias,
                "--ks-pass", "env:HG_HYB_SP",
                "--key-pass", "env:HG_HYB_KP",
                "--signer-lineage", classicalLineageFile.absolutePath,
                "--hybrid-signer-role", "classical",
                "--next-signer",
                "--ks", hybridKsFile.absolutePath,
                "--ks-key-alias", pqcAlias,
                "--ks-pass", "env:HG_HYB_SP",
                "--key-pass", "env:HG_HYB_KP",
                "--signer-lineage", pqcLineageFile.absolutePath,
                "--hybrid-signer-role", "pqc",
                apk.absolutePath
            )
            pb.environment().apply {
                put("HG_OLD_SP", oldSp)
                put("HG_OLD_KP", oldKp)
                put("HG_HYB_SP", hybSp)
                put("HG_HYB_KP", hybKp)
            }
            pb.redirectErrorStream(true)
            val proc = pb.start()
            val output = proc.inputStream.bufferedReader().readText()
            val exitCode = proc.waitFor()
            if (exitCode != 0) {
                throw GradleException("apksigner v3.2 hybrid signing failed (exit $exitCode):\n$output")
            }
            task.logger.lifecycle(
                "Signed ${apk.name} with APK Signature Scheme v3.2 (Hybrid PQC: $classicalAlias + $pqcAlias)"
            )
        }
    }
}

val releaseGuardAction = ReleaseSigningGuardAction(hasReleaseKeystore, allowDebugSignedRelease)
tasks.matching { it.name in setOf("assembleRelease", "bundleRelease", "packageRelease") }
    .configureEach {
        doFirst(releaseGuardAction)
    }

// APK Signature Scheme v3.2 (Hybrid PQC for Android 17 / API 37+):
val hybridStoreProp: String? = localProperties.getProperty("hybridStoreFile")
if (hybridStoreProp != null && hasReleaseKeystore) {
    val hybridSignAction = HybridV32SignAction(
        oldKsFile = rootProject.file(localProperties.getProperty("storeFile")),
        hybridKsFile = rootProject.file(hybridStoreProp),
        classicalLineageFile = rootProject.file(localProperties.getProperty("hybridClassicalLineage")),
        pqcLineageFile = rootProject.file(localProperties.getProperty("hybridPqcLineage")),
        sdkDirProp = localProperties.getProperty("sdk.dir")
            ?: System.getenv("ANDROID_HOME")
            ?: System.getenv("ANDROID_SDK_ROOT")
            ?: "",
        javaBin = localProperties.getProperty("hybridJavaBin") ?: "java",
        oldAlias = localProperties.getProperty("keyAlias"),
        classicalAlias = localProperties.getProperty("hybridClassicalAlias") ?: "hybrid-classical",
        pqcAlias = localProperties.getProperty("hybridPqcAlias") ?: "hybrid-pqc",
        oldSp = localProperties.getProperty("storePassword"),
        oldKp = localProperties.getProperty("keyPassword"),
        hybSp = localProperties.getProperty("hybridStorePassword") ?: localProperties.getProperty("storePassword"),
        hybKp = localProperties.getProperty("hybridKeyPassword")
            ?: localProperties.getProperty("hybridStorePassword")
            ?: localProperties.getProperty("storePassword"),
        releaseApkDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile,
    )
    tasks.matching { it.name == "packageRelease" }.configureEach {
        doLast(hybridSignAction)
    }
}
