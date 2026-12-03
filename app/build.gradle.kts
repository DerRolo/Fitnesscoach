import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// ---------------- Version (Quelle: version.properties) ----------------
val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionName: String = versionProps.getProperty("VERSION_NAME").trim()
val appVersionCode: Int = appVersionName.split(".").let { it[0].toInt() * 10 + it[1].toInt() }

// Repo für Update-Check: vom GitHub-Build automatisch gesetzt (owner/repo), lokal leer
val updateRepo: String = System.getenv("GITHUB_REPOSITORY") ?: ""

// CHANGELOG.md als Asset mitliefern
val changelogAssetDir = layout.buildDirectory.dir("generated/changelogAssets")
val copyChangelog by tasks.registering(Copy::class) {
    from(rootProject.file("CHANGELOG.md"))
    into(changelogAssetDir)
}

android {
    namespace = "de.fitnesscoach"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.fitnesscoach"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    // Leere Umgebungsvariablen (Workflow ohne Keystore-Secret) zählen als "nicht gesetzt".
    val releaseKeystore = System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    // Feste Zugangsdaten: Geheim ist allein die Schlüsseldatei (Secret KEYSTORE_B64).
    // Optional per Umgebungsvariable überschreibbar.
    fun envOr(name: String, default: String) = System.getenv(name)?.takeIf { it.isNotBlank() } ?: default
    val ksPassword = envOr("KEYSTORE_PASSWORD", "fitnesscoach-release")
    val ksAlias = envOr("KEY_ALIAS", "fitnesscoach")

    signingConfigs {
        create("release") {
            val ks = releaseKeystore
            if (ks != null) {
                storeFile = file(ks)
                storePassword = ksPassword
                keyAlias = ksAlias
                keyPassword = ksPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (releaseKeystore != null)
                signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    sourceSets["main"].assets.srcDir(changelogAssetDir)

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        error += "MissingTranslation"
        checkReleaseBuilds = false
    }
}

tasks.named("preBuild") { dependsOn(copyChangelog) }

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime)
    implementation(libs.datastore.preferences)
    implementation(libs.security.crypto)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.reorderable)
    implementation(libs.health.connect)
    testImplementation(libs.junit)
}
