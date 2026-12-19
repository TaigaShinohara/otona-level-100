import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Pre-delivery UI verification standard (AGENTS.md, 2026-11-23):
    // Roborazzi screenshot tests + Robolectric screen tests on the JVM.
    id("io.github.takahirom.roborazzi") version "1.35.0"
}

// Signing policy (decided v0.21.3): debug and release use DIFFERENT keys.
// - debug: persistent key .local/otona.keystore (storePassword/keyAlias/
//   keyPassword in .local/signing.properties), so dev installs can be updated
//   in place even after the build machine is replaced.
// - release: dedicated key referenced by release.* keys in the same file
//   (see README). A leaked/shared debug key must never be the store key.
// All of .local/ is git-ignored; secrets never enter the repository.
val signingPropsFile = rootProject.file(".local/signing.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) signingPropsFile.inputStream().use { load(it) }
}
val releaseStoreFilePath = signingProps.getProperty("release.storeFile") ?: ".local/release.keystore"
val hasReleaseSigning = signingPropsFile.exists() &&
    rootProject.file(releaseStoreFilePath).exists() &&
    listOf("release.storePassword", "release.keyAlias", "release.keyPassword")
        .all { !signingProps.getProperty(it).isNullOrBlank() }
val hasPersistentSigning = signingPropsFile.exists() &&
    rootProject.file(".local/otona.keystore").exists()

android {
    namespace = "com.taigashinohara.otonalevel100"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.taigashinohara.otonalevel100"
        minSdk = 26
        targetSdk = 36
        versionCode = 32
        versionName = "0.25.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFilePath)
                storePassword = signingProps.getProperty("release.storePassword")
                keyAlias = signingProps.getProperty("release.keyAlias")
                keyPassword = signingProps.getProperty("release.keyPassword")
            }
        }
        if (hasPersistentSigning) {
            create("persistent") {
                storeFile = rootProject.file(".local/otona.keystore")
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            if (hasPersistentSigning) signingConfig = signingConfigs.getByName("persistent")
        }
        release {
            // R8 は v0.21.3（PR #8）で有効化が検証されたが、v0.22.0 で
            // 端末AI（ML Kit GenAI Prompt）を組み込んだため OFF に戻す：
            // 端末AI組み込みガイドの鉄則で、R8 が ML Kit GenAI のクラスを
            // 変換すると AICore 連携が壊れ、実機で生成だけが静かに死ぬ
            // （デバッグでは再現しない）。proguardFiles は minify OFF の
            // 間は無効だが、将来の再検証用に PR #8 の指定を残す。
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Release is signed ONLY with a dedicated key (see above); it never
            // falls back to the debug key. Without it the APK stays unsigned.
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }
    // SoundPool reads these straight from the APK.
    androidResources { noCompress += "flac" }
    testOptions {
        unitTests {
            // Robolectric needs the merged manifest/resources on the test classpath.
            isIncludeAndroidResources = true
            all {
                // Roborazzi: record screenshots instead of verifying against
                // goldens (the PNGs are the pre-delivery eyeball evidence).
                it.systemProperty("roborazzi.test.record", "true")
                // On the build VM, Java cannot download Robolectric's
                // android-all at runtime (TLS is intercepted), so use the
                // pre-fetched copy under .local/ when it exists.
                val roboDeps = rootProject.file(
                    providers.gradleProperty("robolectricDependencyDir").getOrElse(".local/robolectric-deps"))
                if (roboDeps.exists()) {
                    it.systemProperty("robolectric.offline", "true")
                    it.systemProperty("robolectric.dependency.dir", roboDeps.absolutePath)
                }
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

// On the build VM the Gradle test executor cannot report results (its
// loopback channel is intercepted), so tests are executed with JUnitCore
// directly — see run_tests.sh. This task dumps the unit-test runtime
// classpath for that runner.
tasks.register("writeTestClasspath") {
    val outFile = layout.buildDirectory.file("test-classpath.txt")
    doLast {
        val cp = configurations.getByName("debugUnitTestRuntimeClasspath").files
        outFile.get().asFile.writeText(cp.joinToString(":") { it.absolutePath })
    }
}

dependencies {
    implementation("androidx.activity:activity:1.10.1")
    // 端末AI（Gemini Nano / AICore）。結果画面の「端末AIのひとこと」生成に
    // 使う。使えない端末では従来のルールベースの褒め言葉へ倒れる。
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta5")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.35.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:1.35.0")
}
