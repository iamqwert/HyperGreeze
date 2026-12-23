// Dependabot alert #11 (GHSA-xxph-c9ww-hj94 / CVE-2026-102554): AGP's plugin
// classpath pulls in guava 33.4.0-jre, vulnerable to a deserialization-driven
// OOM in CompactHashMap/CompactHashSet/MapMakerInternalMap. Force the patched
// release on that classpath only — guava is not on the app runtime classpath
// and never ships in the APK. Keep the -jre suffix: the bare version does not
// exist on Maven Central.
buildscript {
    configurations.classpath {
        resolutionStrategy {
            force("com.google.guava:guava:33.8.0-jre")
            // Dependabot alert #22 (GHSA-cggx-vw4r-j93f / CVE-2026-12860): AGP's
            // build tooling (sdk-common / apkzlib / builder) pulls BouncyCastle
            // 1.80.2, whose RSA PKCS#1 verification has a high-severity flaw
            // (< 1.85). Force the patched set on the build classpath only — it
            // is not on the app runtime classpath and never ships in the APK.
            // Keep bcpkix/bcutil aligned with bcprov.
            force(
                "org.bouncycastle:bcprov-jdk18on:${libs.versions.bouncycastle.get()}",
                "org.bouncycastle:bcpkix-jdk18on:${libs.versions.bouncycastle.get()}",
                "org.bouncycastle:bcutil-jdk18on:${libs.versions.bouncycastle.get()}",
            )
            // AGP 9.x's built-in Kotlin pulls KGP 2.2.10 by default, which cannot
            // read Kotlin 2.5.x metadata (Miuix 0.9.5-rc04+). Force KGP to 2.5.0 so
            // built-in Kotlin + new DSL work cleanly and stay ready for AGP 10.
            force("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

tasks.named<UpdateDaemonJvm>("updateDaemonJvm") {
    languageVersion.set(JavaLanguageVersion.of(21))
    vendor.set(JvmVendorSpec.ADOPTIUM)
}
