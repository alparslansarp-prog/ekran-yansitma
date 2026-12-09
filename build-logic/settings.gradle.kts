// Uygulamalarin ortak derleme eklentileri (Gradle "included build").
// android-sender ve tv-receiver bunu settings.gradle.kts icinde pluginManagement.includeBuild ile kullanir.
dependencyResolutionManagement {
  repositories {
    mavenCentral()
  }
}

rootProject.name = "build-logic"
