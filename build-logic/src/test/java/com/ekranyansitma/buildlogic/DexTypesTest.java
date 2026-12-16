package com.ekranyansitma.buildlogic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DexTypesTest {
  @Rule public TemporaryFolder tmp = new TemporaryFolder();

  /** Yalnizca okuyucunun kullandigi alanlari dolu, gecerli yapida en kucuk dex. */
  static byte[] dex(String... descriptors) {
    int n = descriptors.length;
    int stringIdsOff = 0x70;
    int typeIdsOff = stringIdsOff + 4 * n;
    int dataOff = typeIdsOff + 4 * n;
    ByteArrayOutputStream data = new ByteArrayOutputStream();
    int[] stringOffsets = new int[n];
    for (int i = 0; i < n; i++) {
      stringOffsets[i] = dataOff + data.size();
      byte[] utf = descriptors[i].getBytes(StandardCharsets.UTF_8);
      int len = descriptors[i].length();
      // uleb128 uzunluk
      do {
        int b = len & 0x7F;
        len >>>= 7;
        data.write(len != 0 ? b | 0x80 : b);
      } while (len != 0);
      data.writeBytes(utf);
      data.write(0);
    }
    ByteBuffer buf = ByteBuffer.allocate(dataOff + data.size()).order(ByteOrder.LITTLE_ENDIAN);
    buf.put("dex\n035\0".getBytes(StandardCharsets.US_ASCII));
    buf.putInt(0x38, n).putInt(0x3C, stringIdsOff).putInt(0x40, n).putInt(0x44, typeIdsOff);
    for (int i = 0; i < n; i++) {
      buf.putInt(stringIdsOff + 4 * i, stringOffsets[i]);
      buf.putInt(typeIdsOff + 4 * i, i);
    }
    buf.position(dataOff);
    buf.put(data.toByteArray());
    return buf.array();
  }

  static File apk(File dir, String name, byte[]... dexes) throws Exception {
    File file = new File(dir, name);
    try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
      zip.putNextEntry(new ZipEntry("AndroidManifest.xml"));
      zip.write(new byte[] {1, 2, 3});
      for (int i = 0; i < dexes.length; i++) {
        zip.putNextEntry(new ZipEntry(i == 0 ? "classes.dex" : "classes" + (i + 1) + ".dex"));
        zip.write(dexes[i]);
      }
    }
    return file;
  }

  @Test
  public void dexTipTablosuOkunur() {
    List<String> types = DexTypes.inDex(dex("Lcom/a/Foo;", "Lcom/a/DebugTcpSender;", "[I"), "test");
    assertEquals(List.of("Lcom/a/Foo;", "Lcom/a/DebugTcpSender;", "[I"), types);
  }

  @Test
  public void uzunAdlarIcinCokBaytliUzunlukOkunur() {
    String longName = "Lcom/a/" + "x".repeat(300) + ";";
    assertEquals(List.of(longName), DexTypes.inDex(dex(longName), "test"));
  }

  @Test
  public void apkdakiTumDexDosyalariOkunur() throws Exception {
    File apk = apk(tmp.getRoot(), "a.apk", dex("Lcom/a/A;"), dex("Lcom/a/B;"));
    assertEquals(List.of("Lcom/a/A;", "Lcom/a/B;"), DexTypes.inPackage(apk));
  }

  @Test
  public void aabdekiModullerinDexDosyalariOkunur() throws Exception {
    // Uygulama paketi (.aab): dex dosyalari kokte degil, <modul>/dex/ altinda
    File aab = new File(tmp.getRoot(), "app-release.aab");
    try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(aab))) {
      zip.putNextEntry(new ZipEntry("base/manifest/AndroidManifest.xml"));
      zip.write(new byte[] {1, 2, 3});
      zip.putNextEntry(new ZipEntry("base/dex/classes.dex"));
      zip.write(dex("Lcom/a/A;"));
      zip.putNextEntry(new ZipEntry("base/dex/classes2.dex"));
      zip.write(dex("Lcom/a/DebugTcpSender;"));
      zip.putNextEntry(new ZipEntry("ozellik/dex/classes.dex"));
      zip.write(dex("Lcom/a/C;"));
      // dex olmayan ve baska klasordeki dosyalar okunmaz
      zip.putNextEntry(new ZipEntry("base/root/classes.dex.txt"));
      zip.write(new byte[] {1});
    }
    assertEquals(List.of("Lcom/a/A;", "Lcom/a/DebugTcpSender;", "Lcom/a/C;"), DexTypes.inPackage(aab));
  }

  @Test
  public void dexOlmayanDosyaReddedilir() {
    assertThrows(IllegalArgumentException.class, () -> DexTypes.inDex(new byte[200], "bozuk"));
  }

  @Test
  public void tabloDosyaDisindaysaReddedilir() {
    byte[] bytes = dex("Lcom/a/A;");
    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0x40, 1_000_000);
    assertThrows(IllegalArgumentException.class, () -> DexTypes.inDex(bytes, "bozuk"));
  }

  @Test
  public void tanimlayicidanSinifAdi() {
    assertEquals("com.a.Dis$Ic", DexTypes.className("Lcom/a/Dis$Ic;"));
    assertNull(DexTypes.className("[I"));
    assertNull(DexTypes.className("I"));
  }
}
