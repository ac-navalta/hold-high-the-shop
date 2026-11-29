import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

// Apply Firebase Google Services automatically when app/google-services.json is present.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

// NOTE: there is deliberately no GEMINI_API_KEY build config field.
// `buildConfigField` string constants are recoverable from a shipped APK with
// `strings classes.dex` (R8 does not obfuscate string literals), so a key placed
// here is a public key. The Gemini moderation call is proxied through the Apps
// Script relay instead, which holds the key in Script Properties server-side —
// see docs/EMAIL_RELAY_APPS_SCRIPT.gs (`action: "moderate"`).

val emailWebhookUrl: String = (
    localProps.getProperty("EMAIL_WEBHOOK_URL")
        ?: localProps.getProperty("emailWebhookUrl")
        ?: System.getenv("EMAIL_WEBHOOK_URL")
        ?: ""
    ).trim()

val emailWebhookSecret: String = (
    localProps.getProperty("EMAIL_WEBHOOK_SECRET")
        ?: localProps.getProperty("emailWebhookSecret")
        ?: System.getenv("EMAIL_WEBHOOK_SECRET")
        ?: ""
    ).trim()

val verifyWebUrl: String = (
    localProps.getProperty("VERIFY_WEB_URL")
        ?: localProps.getProperty("verifyWebUrl")
        ?: System.getenv("VERIFY_WEB_URL")
        ?: ""
    ).trim()

// Public host that serves shared listing / seller links (Firebase Hosting, see docs/FIREBASE_SETUP.md).
// Order: SHARE_WEB_HOST override -> VERIFY_WEB_URL host -> <project_id>.web.app from google-services.json.
val shareWebHost: String = run {
    val explicit = (
        localProps.getProperty("SHARE_WEB_HOST")
            ?: System.getenv("SHARE_WEB_HOST")
            ?: ""
        ).trim().removePrefix("https://").substringBefore('/').lowercase()
    val fromVerifyUrl = verifyWebUrl.removePrefix("https://").substringBefore('/').lowercase()
        .takeIf { verifyWebUrl.startsWith("https://") }
        .orEmpty()
    val fromGoogleServices = file("google-services.json").takeIf { it.exists() }
        ?.readText()
        ?.let { Regex("\"project_id\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
        ?.let { "$it.web.app" }
        .orEmpty()
    listOf(explicit, fromVerifyUrl, fromGoogleServices)
        .firstOrNull { it.matches(Regex("[a-z0-9.-]+\\.[a-z]{2,}")) }
        ?: "hold-high-the-shop.web.app"
}

// Every build gets a higher versionCode (the number of commits), so phones and Firebase
// App Tester treat a new APK as an update. Falls back to 1 outside a git checkout.
val gitCommitCount: Int = runCatching {
    providers.exec {
        commandLine("git", "rev-list", "--count", "HEAD")
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().toInt()
}.getOrDefault(1).coerceAtLeast(1)

android {
    namespace = "com.nevergrowold.holdhightheshop"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.nevergrowold.holdhightheshop"
        minSdk = 24
        targetSdk = 37
        versionCode = gitCommitCount
        versionName = "1.0.$gitCommitCount"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "EMAIL_WEBHOOK_URL", "\"${emailWebhookUrl.replace("\"", "\\\"")}\"")
        // Recoverable from the APK, so NOT a secret: it only lets a caller ask the
        // relay to render one of its six fixed campus notices, rate-limited, to a
        // @students.uc-bcf.edu.ph address. Treated as a scanning speed bump only.
        buildConfigField("String", "EMAIL_RELAY_CLIENT_TOKEN", "\"${emailWebhookSecret.replace("\"", "\\\"")}\"")
        buildConfigField("String", "VERIFY_WEB_URL", "\"${verifyWebUrl.replace("\"", "\\\"")}\"")
        buildConfigField("String", "SHARE_WEB_HOST", "\"$shareWebHost\"")
        manifestPlaceholders["shareWebHost"] = shareWebHost
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2",
            )
            it.systemProperty("robolectric.dependency.repo.id", "gcs-maven-central")
        }
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.dynamicanimation)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.material)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.asm)
    testImplementation(libs.asm.commons)
    testImplementation(libs.asm.tree)
    testImplementation(libs.asm.util)

    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}