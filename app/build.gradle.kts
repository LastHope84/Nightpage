import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The signing password is never in the source: it comes from a Gradle property
// or the environment, which CI fills from a repository secret. A checkout
// without either builds unsigned rather than carrying a secret in public.
val persistentKeystore = file("persistent.keystore")
val persistentPassword = providers.gradleProperty("persistentKeystorePassword").orNull
    ?: System.getenv("NIGHTPAGE_KEYSTORE_PASSWORD")
    ?: ""
val usePersistentKeystore = persistentKeystore.exists() && persistentPassword.isNotBlank()
val persistentKeyAlias = providers.gradleProperty("persistentKeyAlias").orNull
    ?: System.getenv("NIGHTPAGE_KEY_ALIAS")
    ?: "nightpage"
val persistentKeyPassword = providers.gradleProperty("persistentKeyPassword").orNull
    ?: System.getenv("NIGHTPAGE_KEY_PASSWORD")
    ?: persistentPassword

android {
    namespace = "com.example.nightpage"
    compileSdk = 35

    // The version lives in a committed file, so a release can be prepared locally
    // and rebuilt anywhere.
    val versionFile = rootProject.file("version.properties")
    val versionProps = Properties().apply {
        if (versionFile.isFile) versionFile.inputStream().use { load(it) }
    }
    val buildNum = providers.gradleProperty("versionCode").orNull?.toIntOrNull()
        ?: versionProps.getProperty("versionCode")?.toIntOrNull() ?: 1
    val buildName = providers.gradleProperty("versionName").orNull
        ?: versionProps.getProperty("versionName") ?: "0.0.0"
    // Overridable so an experimental build can install beside the stable one:
    //   gradle assembleRelease -PappId=io.github.LastHope1984.nightpage -PappLabel="Nightpage (test)"
    // The Kotlin namespace stays com.example.nightpage; only the installed
    // identity changes.
    val appId = providers.gradleProperty("appId").orNull ?: "io.github.LastHope1984.nightpage"
    val appLabel = providers.gradleProperty("appLabel").orNull ?: "Nightpage"
    defaultConfig {
        applicationId = appId
        manifestPlaceholders["appLabel"] = appLabel
        minSdk = 24
        targetSdk = 35
        versionCode = buildNum
        versionName = buildName
    }
    signingConfigs {
        // The password is never in the source. It comes from a Gradle property or
        // the environment, both of which CI fills from a repository secret; a
        // contributor without either simply gets an unsigned build.
        create("persistentDebug") {
            if (usePersistentKeystore) {
                storeFile = persistentKeystore
                storePassword = persistentPassword
                keyAlias = persistentKeyAlias
                keyPassword = persistentKeyPassword
            }
        }
    }
    buildTypes {
        getByName("debug") { if (usePersistentKeystore) signingConfig = signingConfigs.getByName("persistentDebug") }
        // Same key as the debug build, so it installs over it, but not debuggable.
        getByName("release") {
            isMinifyEnabled = false
            if (usePersistentKeystore) signingConfig = signingConfigs.getByName("persistentDebug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    // Pinned rather than the BOM, matching LivreCat's working toolchain.
    implementation("androidx.compose.ui:ui:1.8.2")
    implementation("androidx.compose.material3:material3:1.4.0")
    // The Material 3 1.4.0 line no longer pulls the Material icons in.
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
