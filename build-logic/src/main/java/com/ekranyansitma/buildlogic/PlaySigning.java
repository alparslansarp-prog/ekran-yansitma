package com.ekranyansitma.buildlogic;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.security.CodeSigner;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.HexFormat;
import java.util.Locale;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Play'e yuklenecek uygulama paketinin (.aab) imzasini okur (kapali test hazirligi 2e, 16 Aralik 2026).
 *
 * <p>Paket jar imzasiyla (META-INF) imzalanir. Butun dosyalar ayni sertifikayla imzali olmali; imzasiz veya
 * Android debug anahtariyla imzali paket Play'e gitmemeli.
 */
public final class PlaySigning {
  private PlaySigning() {}

  /**
   * Paketi imzalayan sertifika. Imzasiz, kismen imzali, birden fazla imzaci veya bozuk imza (dosya imzadan
   * sonra degismis) {@link IllegalStateException} / {@link SecurityException} verir.
   */
  public static X509Certificate signer(File bundle) throws IOException {
    X509Certificate found = null;
    int files = 0;
    try (JarFile jar = new JarFile(bundle, true)) {
      for (JarEntry entry : Collections.list(jar.entries())) {
        if (entry.isDirectory() || entry.getName().startsWith("META-INF/")) continue;
        try (InputStream in = jar.getInputStream(entry)) {
          in.readAllBytes(); // imza dogrulamasi okurken yapilir; bozuksa SecurityException
        }
        CodeSigner[] signers = entry.getCodeSigners();
        if (signers == null || signers.length == 0) {
          throw new IllegalStateException("Imzasiz dosya: " + entry.getName() + " (paket imzali degil)");
        }
        if (signers.length != 1) throw new IllegalStateException("Birden fazla imzaci: " + entry.getName());
        Certificate cert = signers[0].getSignerCertPath().getCertificates().get(0);
        if (!(cert instanceof X509Certificate x509)) throw new IllegalStateException("X.509 olmayan sertifika");
        if (found == null) found = x509;
        else if (!found.equals(x509)) throw new IllegalStateException("Dosyalar farkli anahtarlarla imzali: " + entry.getName());
        files++;
      }
    }
    if (found == null || files == 0) throw new IllegalStateException("Pakette imzali dosya yok");
    return found;
  }

  /** Android'in debug anahtari ("CN=Android Debug, O=Android, C=US"). */
  public static boolean isDebugSubject(String subject) {
    // Locale.ROOT: Turkce sistemde "i".toUpperCase() noktali I verir ve debug anahtari taninmazdi
    return subject.replace(" ", "").toUpperCase(Locale.ROOT).contains("CN=ANDROIDDEBUG");
  }

  /** Sertifikanin SHA-256 parmak izi (gizli degildir; Play Console'daki yukleme anahtari degeriyle karsilastirilir). */
  public static String sha256(X509Certificate cert) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
      return HexFormat.ofDelimiter(":").withUpperCase().formatHex(digest);
    } catch (NoSuchAlgorithmException | CertificateEncodingException e) {
      throw new IllegalStateException(e);
    }
  }
}
