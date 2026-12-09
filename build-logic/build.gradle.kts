// Java ile yazildi: Gradle'in kendi Kotlin surumuyle cakisma riski yok, ek indirme gerekmez.
plugins {
  `java-gradle-plugin`
}

java {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
}

gradlePlugin {
  plugins {
    create("releaseApkCheck") {
      id = "ekranyansitma.release-apk-check"
      implementationClass = "com.ekranyansitma.buildlogic.ReleaseApkCheckPlugin"
    }
  }
}

dependencies {
  testImplementation("junit:junit:4.13.2")
}

tasks.test {
  useJUnit()
}
