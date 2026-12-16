package com.ekranyansitma.buildlogic;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/**
 * APK'da veya uygulama paketinde (.aab, Play'e yuklenen) yalnizca-debug sinif olup olmadigini denetler
 * (bkz. {@link ForbiddenClasses}).
 *
 * <p>{@code expectViolations=false}: gercek kontrol, yasak sinif bulunursa derleme basarisiz olur.
 * {@code expectViolations=true}: oz-sinama, debug APK'da yasak siniflarin BULUNMASI gerekir; bulunamazsa
 * kontrolun kendisi bozuk demektir ve derleme basarisiz olur.
 */
public abstract class ReleaseApkCheckTask extends DefaultTask {

  @InputFiles
  @PathSensitive(PathSensitivity.NAME_ONLY)
  public abstract ConfigurableFileCollection getApks();

  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  public abstract ConfigurableFileCollection getDebugSources();

  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  public abstract ConfigurableFileCollection getReleaseSources();

  /** R8 eslemesi: kisaltilan sinif adlarinin ozgunleri buradan okunur. Verildiyse dosya bulunmak zorunda. */
  @InputFiles
  @PathSensitive(PathSensitivity.NAME_ONLY)
  public abstract ConfigurableFileCollection getMappingFiles();

  @Input
  public abstract Property<Boolean> getExpectViolations();

  @OutputFile
  public abstract RegularFileProperty getReport();

  @TaskAction
  public void check() throws IOException {
    List<File> apks = getApks().getFiles().stream()
        .filter(f -> f.isFile() && (f.getName().endsWith(".apk") || f.getName().endsWith(".aab")))
        .sorted()
        .collect(Collectors.toList());
    if (apks.isEmpty()) throw new GradleException("Denetlenecek APK/AAB bulunamadi: " + getApks().getFiles());

    ForbiddenClasses forbidden = ForbiddenClasses.from(
        getDebugSources().getAsFileTree().getFiles(), getReleaseSources().getAsFileTree().getFiles());
    List<String> found = new ArrayList<>();
    for (File apk : apks) {
      for (String descriptor : DexTypes.inPackage(apk)) {
        String name = DexTypes.className(descriptor);
        if (name != null && forbidden.isForbidden(name)) found.add(apk.getName() + ": " + name);
      }
    }
    for (File mapping : getMappingFiles().getFiles()) {
      if (!mapping.isFile()) {
        // Sinif adlari kisaltildigi icin eslemesiz kontrol hicbir sey bulamaz ve yanlislikla gecer
        throw new GradleException("R8 eslemesi yok, release APK denetlenemez: " + mapping);
      }
      for (String name : forbidden.inMapping(Files.readAllLines(mapping.toPath(), StandardCharsets.UTF_8))) {
        found.add(mapping.getName() + ": " + name);
      }
    }

    StringBuilder text = new StringBuilder()
        .append("Denetlenen: ").append(apks.stream().map(File::getName).collect(Collectors.joining(", "))).append('\n')
        .append("Yasak siniflar (src/debug'dan): ").append(forbidden.classes()).append('\n')
        .append("Ek yasak ad parcalari: ").append(ForbiddenClasses.NAME_PATTERNS).append('\n')
        .append("Bulunan: ").append(found.size()).append('\n');
    found.forEach(f -> text.append("  ").append(f).append('\n'));
    File report = getReport().get().getAsFile();
    report.getParentFile().mkdirs();
    Files.writeString(report.toPath(), text, StandardCharsets.UTF_8);

    if (getExpectViolations().get()) {
      if (found.isEmpty()) {
        throw new GradleException("Oz-sinama BASARISIZ: debug APK'da debug siniflari bulunamadi, kontrol bozuk.\n" + text);
      }
      getLogger().lifecycle("Oz-sinama gecti: kontrol debug APK'da {} yasak sinif buldu.", found.size());
    } else {
      if (!found.isEmpty()) {
        throw new GradleException(
            "RELEASE APK'DA YALNIZCA-DEBUG SINIF VAR (sifresiz baglanti veya test ekrani release'e sizmis):\n" + text);
      }
      getLogger().lifecycle("Release APK kontrolu gecti: {} icinde yasak sinif yok.",
          apks.stream().map(File::getName).collect(Collectors.joining(", ")));
    }
  }
}
