package com.ekranyansitma.buildlogic;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.tasks.TaskProvider;

/**
 * Release APK guvenlik kontrolu (proje sahibinin 9 Aralik 2026 karari; CLAUDE.md, FAZ 4 adim 1).
 * Sifresiz debug baglantisi ve test sinyali ekrani yalnizca debug derlemesinde olabilir.
 *
 * <p>Gorevler:
 * <ul>
 *   <li>{@code checkReleaseApk}: {@code assembleRelease}'ten sonra kendiliginden calisir; yasak sinif
 *       varsa derleme basarisiz olur. {@code check}'e de baglidir.
 *   <li>{@code checkReleaseBundle}: ayni kontrol Play'e yuklenen uygulama paketine (.aab); {@code bundleRelease}'ten
 *       sonra kendiliginden calisir, {@code check}'e baglidir (kapali test hazirligi 2f, 16 Aralik 2026).
 *   <li>{@code checkReleaseApkSelfTest}: ayni kontrolu debug APK'ya uygular ve debug siniflarini
 *       BULMASINI bekler (kontrolun gercekten calistiginin kaniti). {@code check}'e baglidir.
 * </ul>
 */
public class ReleaseApkCheckPlugin implements Plugin<Project> {
  @Override
  public void apply(Project project) {
    TaskProvider<ReleaseApkCheckTask> release = project.getTasks().register("checkReleaseApk", ReleaseApkCheckTask.class, t -> {
      t.setGroup("verification");
      t.setDescription("Release APK'da yalnizca-debug sinif (sifresiz baglanti, test ekrani) olmadigini dogrular.");
      t.dependsOn("assembleRelease");
      t.getApks().from(project.getLayout().getBuildDirectory().dir("outputs/apk/release").map(d -> d.getAsFileTree().matching(p -> p.include("*.apk"))));
      t.getDebugSources().from(project.file("src/debug/kotlin"));
      t.getReleaseSources().from(project.file("src/release/kotlin"));
      t.getMappingFiles().from(project.getLayout().getBuildDirectory().file("outputs/mapping/release/mapping.txt"));
      t.getExpectViolations().set(false);
      t.getReport().set(project.getLayout().getBuildDirectory().file("reports/release-apk-check/release.txt"));
    });

    // Play'e yuklenen paket (.aab) ayni kurallarla; R8 eslemesi APK ile ortak
    TaskProvider<ReleaseApkCheckTask> bundle = project.getTasks().register("checkReleaseBundle", ReleaseApkCheckTask.class, t -> {
      t.setGroup("verification");
      t.setDescription("Release uygulama paketinde (.aab) yalnizca-debug sinif olmadigini dogrular.");
      t.dependsOn("bundleRelease");
      t.getApks().from(project.getLayout().getBuildDirectory().dir("outputs/bundle/release").map(d -> d.getAsFileTree().matching(p -> p.include("*.aab"))));
      t.getDebugSources().from(project.file("src/debug/kotlin"));
      t.getReleaseSources().from(project.file("src/release/kotlin"));
      t.getMappingFiles().from(project.getLayout().getBuildDirectory().file("outputs/mapping/release/mapping.txt"));
      t.getExpectViolations().set(false);
      t.getReport().set(project.getLayout().getBuildDirectory().file("reports/release-apk-check/bundle.txt"));
    });

    // Play'e gidecek paket yalniz bu gorevle uretilir: yasak sinif yok ve yukleme anahtariyla imzali. check'e bagli
    // degil, cunku yukleme anahtari yalniz proje sahibinin terminalinde verilir.
    project.getTasks().register("playBundle", PlayBundleTask.class, t -> {
      t.setGroup("publishing");
      t.setDescription("Play'e yuklenecek .aab'yi uretir ve imzasini denetler (debug anahtari veya imzasiz ise reddeder).");
      t.dependsOn("bundleRelease", bundle);
      t.getBundles().from(project.getLayout().getBuildDirectory().dir("outputs/bundle/release").map(d -> d.getAsFileTree().matching(p -> p.include("*.aab"))));
    });

    TaskProvider<ReleaseApkCheckTask> selfTest = project.getTasks().register("checkReleaseApkSelfTest", ReleaseApkCheckTask.class, t -> {
      t.setGroup("verification");
      t.setDescription("Kontrolun kendisini sinar: debug APK'da debug siniflarini bulmasi gerekir.");
      t.dependsOn("assembleDebug");
      t.getApks().from(project.getLayout().getBuildDirectory().dir("outputs/apk/debug").map(d -> d.getAsFileTree().matching(p -> p.include("*.apk"))));
      t.getDebugSources().from(project.file("src/debug/kotlin"));
      t.getReleaseSources().from(project.file("src/release/kotlin"));
      t.getExpectViolations().set(true);
      t.getReport().set(project.getLayout().getBuildDirectory().file("reports/release-apk-check/self-test.txt"));
    });

    // Release her derlendiginde kontrol kendiliginden calisir; basarisizsa derleme basarisiz olur
    project.getTasks().matching(t -> t.getName().equals("assembleRelease")).configureEach(t -> t.finalizedBy(release));
    project.getTasks().matching(t -> t.getName().equals("bundleRelease")).configureEach(t -> t.finalizedBy(bundle));
    project.getTasks().matching(t -> t.getName().equals("check")).configureEach(t -> t.dependsOn(release, bundle, selfTest));
  }
}
