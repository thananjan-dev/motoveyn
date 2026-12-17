import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.motoveyn.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.motoveyn.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 4
        versionName = "1.1.1"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KEYSTORE_FILE")
            if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ksPath = System.getenv("KEYSTORE_FILE")
            signingConfig = if (!ksPath.isNullOrBlank() && file(ksPath).exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    val composeBom = platform("androidx.compose:compose-bom:2025.01.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.activity:activity-compose:1.13.0")

    // Jetpack Compose + Material 3 (Dynamic Material You)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.datastore:datastore-preferences:1.3.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}

// Package Bajaj's original offline without hosting a second PDF in the source repository.
val manualAssets = layout.buildDirectory.dir("generated/ownerManual")
val prepareOwnerManual = tasks.register("prepareOwnerManual") {
    val source = "https://cdn.bajajauto.com/-/media/Assets/bajajauto/customer-service/owners-manual/Owners-Manual-Pdf/Pulsar-NS200.pdf"
    val sha256 = "59ec13fe49bbfe00bd73c870f9937bba51053d96670884292c5d78b0f67cfff7"
    val pdf = manualAssets.map { it.file("ns200-71120193.pdf") }
    inputs.property("source", source)
    inputs.property("sha256", sha256)
    outputs.file(pdf)
    doLast {
        val file = pdf.get().asFile
        fun valid(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) } == sha256
        if (!file.exists() || !valid(file.readBytes())) {
            val connection = URI(source).toURL().openConnection().apply {
                connectTimeout = 30000
                readTimeout = 90000
            }
            val bytes = connection.getInputStream().use { it.readBytes() }
            check(valid(bytes)) { "Bajaj PDF changed. Verify the edition before updating its checksum." }
            file.parentFile.mkdirs()
            file.writeBytes(bytes)
        }
    }
}
android.sourceSets.getByName("main").assets.directories.add(manualAssets.get().asFile.absolutePath)
tasks.named("preBuild").configure { dependsOn(prepareOwnerManual) }
