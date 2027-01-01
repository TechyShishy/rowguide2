import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services) apply false
}

// The owner supplies google-services.json; without it the app runs against a demo project.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Point a debug build at the local Firebase emulators: -PfirebaseEmulator=true
val firebaseEmulator = providers.gradleProperty("firebaseEmulator").orNull.toBoolean()

// Upload key: keystore.properties (gitignored) or ANDROID_KEYSTORE_* environment variables.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(property: String, env: String): String? =
    keystoreProperties.getProperty(property) ?: providers.environmentVariable(env).orNull

// Play refuses a version code it has seen. The commit count rises with every commit on main.
fun git(vararg arguments: String): String = providers.exec {
    commandLine("git", *arguments)
}.standardOutput.asText.get().trim()

val commitCount: Int by lazy {
    check(git("rev-parse", "--is-shallow-repository") == "false") {
        "The version code counts commits; fetch the full history (git fetch --unshallow)."
    }
    git("rev-list", "--count", "HEAD").toInt()
}

// "2.0.1" on the tag v2.0.1; later commits add their distance and hash, as in "2.0.1-2-gabc1234".
val tagVersion: String by lazy {
    git("describe", "--tags", "--match", "v[0-9]*", "--always").removePrefix("v")
}

// A physical device may be attached over wireless adb. Connected tests uninstall the app and wipe its
// data, and an emulator build cannot sign in, so neither may reach anything but an emulator.
val androidSerial: String = providers.environmentVariable("ANDROID_SERIAL").orNull.orEmpty()
gradle.taskGraph.whenReady {
    val reachesDevice = allTasks.any {
        (it.name.startsWith("connected") && it.name.endsWith("AndroidTest")) ||
            (firebaseEmulator && it.name.startsWith("install"))
    }
    require(!reachesDevice || Regex("emulator-\\d+").matches(androidSerial)) {
        "Set ANDROID_SERIAL to an emulator (for example emulator-5580): test builds and runs must not reach a physical device."
    }
}

android {
    namespace = "com.techyshishy.rowguide2"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.techyshishy.rowguide2"
        minSdk = 28
        targetSdk = 36
        versionCode = commitCount
        versionName = tagVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val storePath = signingValue("storeFile", "ANDROID_KEYSTORE_FILE")
        if (storePath != null) {
            create("release") {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "ANDROID_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "ANDROID_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Installs beside the release app, whose data it must not share or replace.
            applicationIdSuffix = ".debug"
            buildConfigField("boolean", "FIREBASE_EMULATOR", firebaseEmulator.toString())
        }
        release {
            buildConfigField("boolean", "FIREBASE_EMULATOR", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        // Synthetic fixtures shared by unit and instrumented tests.
        getByName("test").resources.srcDir("src/sharedTest/resources")
        getByName("test").java.srcDir("src/sharedTest/java")
        getByName("androidTest").java.srcDir("src/sharedTest/java")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore.ktx)
    implementation(libs.firebase.auth.ktx)
    implementation(libs.firebase.storage.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.identity.googleid)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.uiautomator)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
