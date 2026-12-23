import java.security.KeyStore
import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Pre-delivery UI verification standard (AGENTS.md, 2026-11-23):
    // Roborazzi screenshot tests + Robolectric screen tests on the JVM.
    id("io.github.takahirom.roborazzi") version "1.35.0"
}

// Keep development keys separate from the Play upload key.
// A public checkout without credentials can still run tests and build locally.
fun com.android.build.api.dsl.ApkSigningConfig.useDedicatedKey(
    path: String,
    expectedSha256: String,
) {
    val key = rootProject.file(".local/$path.keystore")
    val settings = key.resolveSibling("signing.properties")
    check(key.isFile && settings.isFile) { "Incomplete signing files for $name" }
    val props = Properties().apply { settings.inputStream().use { load(it) } }
    fun required(field: String) = props.getProperty(field)?.takeIf { it.isNotBlank() }
        ?: throw GradleException("Missing $field for $name")
    val alias = required("keyAlias")
    val password = required("storePassword")
    val store = KeyStore.getInstance("PKCS12")
    key.inputStream().use { store.load(it, password.toCharArray()) }
    check(store.isKeyEntry(alias)) { "Missing signing key for $name" }
    val fingerprint = MessageDigest.getInstance("SHA-256")
        .digest(store.getCertificate(alias).encoded).joinToString("") { "%02x".format(it) }
    check(fingerprint == expectedSha256) { "Unexpected signing certificate for $name" }
    storeFile = key
    storePassword = password
    keyAlias = alias
    keyPassword = required("keyPassword")
}

val hasReleaseSigning = rootProject.file(".local/otona-level-100.keystore").exists() ||
    rootProject.file(".local/signing.properties").exists()
val hasPersistentSigning = rootProject.file(".local/debug/otona-level-100-debug.keystore").exists() ||
    rootProject.file(".local/debug/signing.properties").exists()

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
                useDedicatedKey("otona-level-100", "f96b236a6083e73f3d9170bb249ef50cd91a017c034cc425fe7c0bce7a1e0caf")
            }
        }
        if (hasPersistentSigning) {
            create("persistent") {
                useDedicatedKey("debug/otona-level-100-debug", "ffa82b0db42169e4fc5875f94b01b46783dee0426adc94b5dd80d9cefbbf43e3")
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
    // 初回の案内のページ送り（OnboardingScreen）。
    implementation("androidx.viewpager:viewpager:1.0.0")
    // 端末AI（Gemini Nano / AICore）。結果画面の「端末AIのひとこと」生成に
    // 使う。使えない端末では従来のルールベースの褒め言葉へ倒れる。
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta5")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.35.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:1.35.0")
}
