package com.ekranyansitma.buildlogic;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Release'e girmemesi gereken siniflar.
 *
 * <p>Liste elle yazilmaz: {@code src/debug} altindaki Kotlin dosyalarinin ust duzey siniflarindan ve
 * dosya siniflarindan ({@code DosyaKt}) cikarilir. Ayni tam adla {@code src/release}'te de olan siniflar
 * (orn. her iki derlemede farkli icerikli {@code Transport}) haric tutulur. Ek olarak adinda
 * {@link #NAME_PATTERNS} parcalarindan biri gecen her sinif yasaktir.
 */
public final class ForbiddenClasses {
  /** Sifresiz baglanti ve test ekrani siniflarinin ad parcalari (debug klasoru disina tasinsalar bile). */
  public static final List<String> NAME_PATTERNS = List.of("DebugTcp", "PlainTcp", "TestSignal");

  private static final Pattern PACKAGE = Pattern.compile("(?m)^package\\s+([\\w.]+)");
  private static final Pattern DECLARATION = Pattern.compile(
      "(?m)^(?:(?:public|internal|private)\\s+)?"
          + "(?:(?:data|sealed|abstract|open|enum|annotation|value|fun)\\s+)*"
          + "(?:class|object|interface)\\s+(\\w+)");

  private static final Pattern QUALIFIED_NAME = Pattern.compile("[\\w$]+(?:\\.[\\w$]+)+");

  private final Set<String> classes;

  private ForbiddenClasses(Set<String> classes) {
    this.classes = classes;
  }

  /** Iki kaynak kumesi de Kotlin dosyalaridir; .kt olmayanlar yok sayilir. */
  public static ForbiddenClasses from(Collection<File> debugSources, Collection<File> releaseSources) throws IOException {
    Set<String> result = declared(debugSources);
    result.removeAll(declared(releaseSources));
    return new ForbiddenClasses(result);
  }

  public Set<String> classes() {
    return classes;
  }

  /** Tam sinif adi yasak mi? Ic siniflar ({@code Ad$Ic}) da kapsanir. */
  public boolean isForbidden(String className) {
    String simple = className.substring(className.lastIndexOf('.') + 1);
    for (String pattern : NAME_PATTERNS) {
      if (simple.contains(pattern)) return true;
    }
    for (String forbidden : classes) {
      if (className.equals(forbidden) || className.startsWith(forbidden + "$")) return true;
    }
    return false;
  }

  /**
   * R8 eslemesindeki ({@code mapping.txt}) yasak siniflar. Yalnizca sinif satirlari degil uye satirlari da
   * taranir: R8 bir sinifi baska sinifin icine gomerse (inline) sinif satiri kalmaz, kodun nereden geldigi
   * yalnizca uye satirinda yazar ({@code 1:3:void ozgun.Sinif.metot(int):10:12 -> a}).
   */
  public Set<String> inMapping(Collection<String> lines) {
    Set<String> found = new TreeSet<>();
    for (String line : lines) {
      if (line.stripLeading().startsWith("#")) continue;
      int arrow = line.lastIndexOf(" -> ");
      if (arrow < 0) continue;
      Matcher names = QUALIFIED_NAME.matcher(line.substring(0, arrow));
      while (names.find()) {
        String name = names.group();
        if (isForbidden(name)) {
          found.add(name);
        } else if (Character.isWhitespace(line.charAt(0))) {
          String owner = name.substring(0, name.lastIndexOf('.')); // "Sinif.metot" -> "Sinif"
          if (isForbidden(owner)) found.add(owner);
        }
      }
    }
    return found;
  }

  static Set<String> declared(Collection<File> sources) throws IOException {
    Set<String> result = new TreeSet<>();
    for (File file : sources) {
      if (!file.isFile() || !file.getName().endsWith(".kt")) continue;
      String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
      Matcher pkg = PACKAGE.matcher(text);
      String prefix = pkg.find() ? pkg.group(1) + "." : "";
      Matcher decl = DECLARATION.matcher(text);
      while (decl.find()) result.add(prefix + decl.group(1));
      String fileName = file.getName().substring(0, file.getName().length() - ".kt".length());
      result.add(prefix + fileName + "Kt");
    }
    return result;
  }
}
