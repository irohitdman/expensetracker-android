import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Sign-in needs the Firebase project file from Rohit's Firebase console. Without it the app
// still builds and runs; the account screens say sign-in isn't set up.

// Play Store upload key: read from keystore.properties (not checked in). Without it, release
// builds are signed with the local debug key, which is fine for sideloading only.
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "app.expenseslog"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.monkeylabs.expensetracker"
        minSdk = 26
        targetSdk = 36
        versionCode = 31
        versionName = "0.10.3"
    }

    signingConfigs {
        if (keystoreProps.getProperty("storeFile") != null) {
            create("upload") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = false
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":core:sms-parser"))
    implementation(project(":core:categorizer"))
    implementation(project(":core:insights"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)

    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.biometric)
    // Google Drive backup: only to authorise the drive.appdata scope (no Kharcha account).
    implementation(libs.play.services.auth)
    implementation(libs.androidx.fragment)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}

// E0 standing rule: the back gesture never scales or zooms. This check runs before every build and fails it if
// (1) any screen or sheet transition uses scaleIn/scaleOut, (2) a NavHost leaves out the predictive pop
// transitions (the library's default predictive pop scales the page down), or (3) a Material bottom sheet keeps
// its own back handling (it shrinks the sheet while swiping), or (4) a predictive back handler sets a scale.
val checkBackNoScale by tasks.registering {
    val src = fileTree("src/main/kotlin") { include("**/*.kt") }
    inputs.files(src)
    doLast {
        val problems = mutableListOf<String>()
        src.files.sortedBy { it.path }.forEach { f ->
            val text = f.readText()
            val name = f.name
            Regex("""\bscale(In|Out)\s*\(""").findAll(text).forEach { problems += "$name: ${it.value} (no scaling transitions)" }
            Regex("""\bNavHost\s*\(""").findAll(text).forEach { m ->
                val call = text.substring(m.range.first, minOf(text.length, m.range.first + 3000))
                if (!call.contains("predictivePopEnterTransition") || !call.contains("predictivePopExitTransition"))
                    problems += "$name: NavHost without predictivePopEnterTransition/predictivePopExitTransition (the default scales)"
            }
            Regex("""\bModalBottomSheet\s*\(""").findAll(text).forEach { m ->
                val call = text.substring(m.range.first, minOf(text.length, m.range.first + 1500))
                if (!call.contains("shouldDismissOnBackPress = false")) problems += "$name: ModalBottomSheet must set shouldDismissOnBackPress = false (its predictive back scales)"
            }
            Regex("""PredictiveBackHandler""").findAll(text).forEach { m ->
                val near = text.substring(m.range.first, minOf(text.length, m.range.first + 1500))
                if (Regex("""scale[XY]\s*=""").containsMatchIn(near)) problems += "$name: PredictiveBackHandler sets a scale"
            }
        }
        if (problems.isNotEmpty()) throw GradleException("Back gesture must not scale (E0):\n  " + problems.joinToString("\n  "))
    }
}
tasks.named("preBuild") { dependsOn(checkBackNoScale) }
