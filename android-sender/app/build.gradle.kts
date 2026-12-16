plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  // Release APK'da yalnizca-debug sinif kalmadigini her release derlemesinde dogrular (FAZ 4 adim 1)
  id("ekranyansitma.release-apk-check")
}

android {
  namespace = "com.ekranyansitma.sender"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.ekranyansitma.sender"
    // AudioPlaybackCapture icin en az Android 10 (API 29)
    minSdk = 29
    targetSdk = 36
    // Play'e her yuklemede versionCode bir artar (ayni numara ikinci kez yuklenemez). 0.9.x: kapali test.
    versionCode = 1
    versionName = "0.9.0"
  }

  signingConfigs {
    // Yukleme anahtari (docs/kapali-test-hazirligi.md, 2e). Dosya yolu ve sifresi YALNIZ proje sahibinin
    // terminalinde ortam degiskeniyle verilir; depoya, bir dosyaya veya kalici ayara yazilmaz.
    providers.environmentVariable("EKRANYANSITMA_ANAHTAR").orNull?.let { path ->
      create("yukleme") {
        storeFile = file(path)
        storePassword = providers.environmentVariable("EKRANYANSITMA_ANAHTAR_SIFRESI").orNull
          ?: throw GradleException("EKRANYANSITMA_ANAHTAR verildi ama EKRANYANSITMA_ANAHTAR_SIFRESI yok")
        keyAlias = "yukleme"
        keyPassword = storePassword
      }
    }
  }

  buildTypes {
    release {
      // Anahtar verilmediyse yalniz cihaz denemesi icin debug anahtari; Play paketi ("playBundle") o zaman reddedilir
      signingConfig = signingConfigs.findByName("yukleme") ?: signingConfigs.getByName("debug")
      // R8: kullanilmayan kodu ve kaynaklari atar, adlari kisaltir. Cokme kayitlarini okumak icin
      // app/build/outputs/mapping/release/mapping.txt gerekir (yayinlanan her surumunki saklanmali)
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  // Birim testlerinde android.util.Log gibi cagrilar varsayilan deger dondursun (StreamClientTest)
  testOptions {
    unitTests.isReturnDefaultValues = true
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

dependencies {
  // Ortak protokol kodu: ../protocol-spec (settings.gradle.kts icinde includeBuild)
  implementation("com.ekranyansitma:protocol-spec")

  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Eslesmis TV'ler ve baglanti gecmisi (docs/protokol.md 3.5); yalnizca gizli olmayan bilgiler
  implementation(libs.androidx.datastore)

  // QR ile eslesme (docs/protokol.md 3.2): kamera onizlemesi ve kare analizi (CameraX), QR cozme (ZXing)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.zxing.core)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}
