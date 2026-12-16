package com.ekranyansitma.buildlogic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ForbiddenClassesTest {
  @Rule public TemporaryFolder tmp = new TemporaryFolder();

  private File kt(String name, String text) throws Exception {
    File f = new File(tmp.getRoot(), name + "-" + System.nanoTime());
    f.mkdirs();
    File file = new File(f, name);
    Files.writeString(file.toPath(), text, StandardCharsets.UTF_8);
    return file;
  }

  private ForbiddenClasses sample() throws Exception {
    File debugTransport = kt("Transport.kt", "package com.x.stream\n\nobject Transport {\n  class Nested\n}\n");
    File debugSender = kt("Gonderici.kt", "package com.x.stream\n\ninternal class Gonderici(\n  val a: Int,\n)\n");
    File screen = kt("Ekran.kt", "package com.x.debug\n\nclass Ekran : Activity()\nprivate data class Yardimci(val b: Int)\n");
    File releaseTransport = kt("Transport.kt", "package com.x.stream\n\nobject Transport\n");
    return ForbiddenClasses.from(List.of(debugTransport, debugSender, screen), List.of(releaseTransport));
  }

  @Test
  public void debugSiniflariYasakReleaseteAyniAdliOlanlarDegil() throws Exception {
    assertEquals(
        Set.of("com.x.stream.Gonderici", "com.x.stream.GondericiKt", "com.x.debug.Ekran", "com.x.debug.Yardimci", "com.x.debug.EkranKt"),
        sample().classes());
  }

  @Test
  public void icSiniflarDaYasak() throws Exception {
    ForbiddenClasses f = sample();
    assertTrue(f.isForbidden("com.x.stream.Gonderici$Companion"));
    assertTrue(f.isForbidden("com.x.debug.Ekran$onCreate$1"));
    assertFalse("benzer adli baska sinif yasak sayilmamali", f.isForbidden("com.x.stream.GondericiFabrikasi"));
    assertFalse(f.isForbidden("com.x.stream.Transport"));
  }

  @Test
  public void adParcasiYasagiKlasordenBagimsiz() throws Exception {
    ForbiddenClasses f = ForbiddenClasses.from(List.of(), List.of());
    assertTrue(f.isForbidden("com.x.main.DebugTcpSender"));
    assertTrue(f.isForbidden("com.x.PlainTcpReceiver$1"));
    assertTrue(f.isForbidden("com.x.ui.TestSignalActivity"));
    assertFalse(f.isForbidden("com.x.ui.MainActivity"));
  }

  @Test
  public void r8EslemesindeAdiDegisenVeGomulenSinifBulunur() throws Exception {
    ForbiddenClasses f = sample();
    // Adi degistirilmis sinif
    assertEquals(Set.of("com.x.stream.Gonderici"), f.inMapping(List.of("com.x.stream.Gonderici -> a.b:")));
    // Baska sinifin icine gomulmus metot: sinif satiri yok
    assertEquals(Set.of("com.x.stream.Gonderici"), f.inMapping(List.of(
        "com.x.MainActivity -> a.a:",
        "    1:3:void com.x.stream.Gonderici.baglan(java.lang.String):10:12 -> onCreate")));
    assertEquals(Set.of("com.x.DebugTcpConnector"), f.inMapping(List.of(
        "    4:4:java.net.Socket com.x.DebugTcpConnector.connect(java.lang.String,int):7 -> a")));
    // Temiz esleme
    assertEquals(Set.of(), f.inMapping(List.of(
        "# {\"id\":\"sourceFile\",\"fileName\":\"Gonderici.kt\"}",
        "com.x.stream.GondericiFabrikasi -> a.c:",
        "    1:1:void com.x.stream.Transport.ac():3:3 -> a")));
  }

  @Test
  public void eklenenDebugSinifiSahteApkdaYakalanir() throws Exception {
    // Kapi kriteri 1'in birim duzeyindeki karsiligi: release'e bilerek debug sinifi konursa bulunur
    File apk = DexTypesTest.apk(tmp.getRoot(), "release.apk",
        DexTypesTest.dex("Lcom/x/MainActivity;", "Lcom/x/stream/Transport;"),
        DexTypesTest.dex("Lcom/x/stream/Gonderici;"));
    ForbiddenClasses f = sample();
    List<String> found = DexTypes.inPackage(apk).stream()
        .map(DexTypes::className).filter(n -> n != null && f.isForbidden(n)).toList();
    assertEquals(List.of("com.x.stream.Gonderici"), found);
  }
}
