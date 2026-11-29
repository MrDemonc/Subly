import java.io.FileInputStream
import java.util.Properties

val keystorePropertiesFile = layout.projectDirectory.file("../keystore.properties").asFile
val keystoreProperties = Properties()

if (keystorePropertiesFile.exists()) {
  keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.plugin.compose")
}

android {
  namespace = "com.demonlab.subly"
  compileSdk = 37

  java {
    toolchain {
      languageVersion = JavaLanguageVersion.of(21)
    }
  }

  defaultConfig {
    applicationId = "com.demonlab.subly"
    minSdk = 26
    targetSdk = 37

    versionCode = 1
    versionName = "0.0.1"
  }

  val storePath = keystoreProperties.getProperty("storeFile")
  val storePassword = keystoreProperties.getProperty("storePassword")
  val keyAlias = keystoreProperties.getProperty("keyAlias")
  val keyPassword = keystoreProperties.getProperty("keyPassword")

  val keystoreFile = storePath?.takeIf { it.isNotBlank() }?.let {
    rootProject.file(it).takeIf { f -> f.exists() && f.length() > 0 }
      ?: file(it).takeIf { f -> f.exists() && f.length() > 0 }
  }

  val isSigningConfigured = keystoreFile != null &&
    !storePassword.isNullOrBlank() &&
    !keyAlias.isNullOrBlank() &&
    !keyPassword.isNullOrBlank()

  signingConfigs {
    create("release") {
      if (isSigningConfigured) {
        storeFile = keystoreFile
        this.storePassword = storePassword
        this.keyAlias = keyAlias
        this.keyPassword = keyPassword
      }
    }
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
      )
      signingConfig = if (isSigningConfigured) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debug")
      }
    }
  }
}

dependencies {
  implementation(platform("androidx.compose:compose-bom:2026.11.01"))

  implementation("androidx.core:core-ktx:1.19.1")
  implementation("androidx.activity:activity-compose:1.13.0")
  implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
  implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
  implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.1")
  implementation("androidx.navigation:navigation-compose:2.10.2")

  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.ui:ui-tooling-preview")
  implementation("androidx.compose.foundation:foundation")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")

  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

  debugImplementation("androidx.compose.ui:ui-tooling")
}
