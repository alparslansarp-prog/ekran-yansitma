package com.ekranyansitma.buildlogic;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * APK veya uygulama paketi (.aab) icindeki dex dosyalarinin tip tablosunu okur (Android dex bicimi, "type_ids").
 * Tablo, uygulamanin tanimladigi ve kullandigi tum siniflari icerir; tanimlayici bicimi
 * {@code Lcom/ornek/Sinif;}.
 */
public final class DexTypes {
  /** APK: {@code classes*.dex} kokte. AAB: her modulun altinda {@code <modul>/dex/classes*.dex} (orn. {@code base/dex/}). */
  private static final Pattern DEX_ENTRY = Pattern.compile("(?:[^/]+/dex/)?classes\\d*\\.dex");
  private static final int HEADER_SIZE = 0x70;
  private static final int STRING_IDS_OFF = 0x3C;
  private static final int TYPE_IDS_SIZE = 0x40;
  private static final int TYPE_IDS_OFF = 0x44;

  private DexTypes() {}

  /** APK'daki veya AAB'deki tum classes*.dex dosyalarinin tip tanimlayicilari. */
  public static List<String> inPackage(File pkg) throws IOException {
    List<String> types = new ArrayList<>();
    try (ZipFile zip = new ZipFile(pkg)) {
      Enumeration<? extends ZipEntry> entries = zip.entries();
      for (ZipEntry entry : Collections.list(entries)) {
        if (!DEX_ENTRY.matcher(entry.getName()).matches()) continue;
        try (InputStream in = zip.getInputStream(entry)) {
          types.addAll(inDex(in.readAllBytes(), entry.getName()));
        }
      }
    }
    return types;
  }

  /** Tek bir dex dosyasinin tip tanimlayicilari. Bicim bozuksa {@link IllegalArgumentException}. */
  public static List<String> inDex(byte[] dex, String name) {
    if (dex.length < HEADER_SIZE || dex[0] != 'd' || dex[1] != 'e' || dex[2] != 'x' || dex[3] != '\n') {
      throw new IllegalArgumentException(name + " dex dosyasi degil");
    }
    ByteBuffer buf = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN);
    int stringIdsOff = buf.getInt(STRING_IDS_OFF);
    int typeIdsSize = buf.getInt(TYPE_IDS_SIZE);
    int typeIdsOff = buf.getInt(TYPE_IDS_OFF);
    checkRange(name, typeIdsOff, (long) typeIdsSize * 4, dex.length);

    List<String> types = new ArrayList<>(typeIdsSize);
    for (int i = 0; i < typeIdsSize; i++) {
      int descriptorIdx = buf.getInt(typeIdsOff + 4 * i);
      checkRange(name, stringIdsOff + 4L * descriptorIdx, 4, dex.length);
      int pos = buf.getInt(stringIdsOff + 4 * descriptorIdx);
      // string_data_item: uleb128 uzunluk (UTF-16 birimi), ardindan 0 ile biten MUTF-8
      while (pos < dex.length && (dex[pos] & 0x80) != 0) pos++;
      pos++;
      int end = pos;
      while (end < dex.length && dex[end] != 0) end++;
      if (end >= dex.length) throw new IllegalArgumentException(name + ": bozuk dizgi tablosu");
      types.add(new String(dex, pos, end - pos, StandardCharsets.UTF_8));
    }
    return types;
  }

  /** {@code Lcom/ornek/Dis$Ic;} -> {@code com.ornek.Dis$Ic}; sinif olmayan tipler (dizi, ilkel) icin null. */
  public static String className(String descriptor) {
    if (!descriptor.startsWith("L") || !descriptor.endsWith(";")) return null;
    return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
  }

  private static void checkRange(String name, long offset, long length, int size) {
    if (offset < 0 || offset + length > size) throw new IllegalArgumentException(name + ": tablo dosya disinda");
  }
}
