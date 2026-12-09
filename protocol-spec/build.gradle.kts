import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Gonderici ve alicinin ortak kullandigi protokol kodu (docs/protokol.md).
// Saf Kotlin/JVM: Android'e bagimli degil, testleri cihazsiz calisir.
// Ag baglantisi veya sifreleme icermez; yalnizca cerceveleri yazar/okur.

plugins {
  kotlin("jvm") version "2.3.20"
  kotlin("plugin.serialization") version "2.3.20"
}

// Uygulamalar includeBuild ile "com.ekranyansitma:protocol-spec" olarak kullanir
group = "com.ekranyansitma"
version = "0.1.0"

java {
  // Android uygulamalari Java 17 hedefliyor
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_17)
  }
}

dependencies {
  // 1.11.0, Kotlin 2.3.20 ile uyumlu son surum (1.12+ Kotlin 2.4 istiyor)
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
  // PIN eslesmesi icin J-PAKE (RFC 8236), docs/protokol.md bolum 8 soru 1.
  // 1.87: Kasim 2026 surumu; 1.85 oncesini etkileyen 2026 guvenlik aciklari kapali.
  implementation("org.bouncycastle:bcprov-jdk18on:1.87")
  testImplementation(kotlin("test"))
}

tasks.test {
  useJUnit()
}
