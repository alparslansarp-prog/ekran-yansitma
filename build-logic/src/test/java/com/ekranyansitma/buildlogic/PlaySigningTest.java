package com.ekranyansitma.buildlogic;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Imzali paketle deneme gercek derlemede yapilir (gecici bir deneme anahtariyla; docs/test-sonuclari). */
public class PlaySigningTest {
  @Rule public TemporaryFolder tmp = new TemporaryFolder();

  @Test
  public void imzasizPaketReddedilir() throws Exception {
    File aab = new File(tmp.getRoot(), "app-release.aab");
    try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(aab))) {
      zip.putNextEntry(new ZipEntry("base/manifest/AndroidManifest.xml"));
      zip.write(new byte[] {1, 2, 3});
      zip.putNextEntry(new ZipEntry("base/dex/classes.dex"));
      zip.write(DexTypesTest.dex("Lcom/a/A;"));
    }
    assertThrows(IllegalStateException.class, () -> PlaySigning.signer(aab));
  }

  @Test
  public void bosPaketReddedilir() throws Exception {
    File aab = new File(tmp.getRoot(), "bos.aab");
    try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(aab))) {
      zip.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
      zip.write("Manifest-Version: 1.0\r\n\r\n".getBytes());
    }
    assertThrows(IllegalStateException.class, () -> PlaySigning.signer(aab));
  }

  @Test
  public void androidDebugSertifikasiTaninir() {
    // Java'nin X500 yazimi ve keytool'un yazimi
    assertTrue(PlaySigning.isDebugSubject("C=US,O=Android,CN=Android Debug"));
    assertTrue(PlaySigning.isDebugSubject("CN=Android Debug, O=Android, C=US"));
    assertFalse(PlaySigning.isDebugSubject("CN=Ekran Yansitma Yukleme, C=TR"));
  }
}
