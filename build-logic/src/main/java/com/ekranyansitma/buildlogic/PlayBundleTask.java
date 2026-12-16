package com.ekranyansitma.buildlogic;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/**
 * Play'e yuklenecek paketin son kontrolu: tek bir .aab var ve yukleme anahtariyla imzali (debug anahtariyla
 * veya imzasiz degil). Yasak sinif kontrolu ({@code checkReleaseBundle}) bu gorevden once calisir.
 */
public abstract class PlayBundleTask extends DefaultTask {

  @InputFiles
  @PathSensitive(PathSensitivity.NAME_ONLY)
  public abstract ConfigurableFileCollection getBundles();

  @TaskAction
  public void check() throws IOException {
    List<File> bundles = getBundles().getFiles().stream()
        .filter(f -> f.isFile() && f.getName().endsWith(".aab"))
        .sorted()
        .collect(Collectors.toList());
    if (bundles.size() != 1) throw new GradleException("Tek bir .aab bekleniyordu, bulunan: " + bundles);
    File bundle = bundles.get(0);

    X509Certificate cert;
    try {
      cert = PlaySigning.signer(bundle);
    } catch (IllegalStateException | SecurityException e) {
      throw new GradleException("PLAY PAKETI REDDEDILDI: " + e.getMessage()
          + "\nYukleme anahtari verilmemis olabilir (EKRANYANSITMA_ANAHTAR, EKRANYANSITMA_ANAHTAR_SIFRESI).", e);
    }
    String subject = cert.getSubjectX500Principal().getName();
    if (PlaySigning.isDebugSubject(subject)) {
      throw new GradleException("PLAY PAKETI REDDEDILDI: debug anahtariyla imzali (" + subject + ").\n"
          + "Yukleme anahtarini ortam degiskenleriyle verin: EKRANYANSITMA_ANAHTAR ve EKRANYANSITMA_ANAHTAR_SIFRESI.");
    }
    getLogger().lifecycle("Play paketi hazir: {}\n  boyut: {} bayt\n  dosya SHA-256: {}\n  imzalayan: {}\n"
            + "  yukleme sertifikasi SHA-256: {}\n  (Play Console'daki yukleme anahtari parmak iziyle ayni olmali)",
        bundle, bundle.length(), fileSha256(bundle), subject, PlaySigning.sha256(cert));
  }

  private static String fileSha256(File file) throws IOException {
    try (InputStream in = new DigestInputStream(Files.newInputStream(file.toPath()), MessageDigest.getInstance("SHA-256"))) {
      in.transferTo(java.io.OutputStream.nullOutputStream());
      return HexFormat.of().formatHex(((DigestInputStream) in).getMessageDigest().digest());
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
