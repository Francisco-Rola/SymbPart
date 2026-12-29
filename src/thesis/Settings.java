package thesis;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Read JVM overrides at the boundary of each run. */
final class Settings {
  private Settings() {}

  static String value(String key, String fallback) {
    String raw = System.getProperty("symbpart." + key, fallback).trim();
    if (raw.isEmpty()) throw invalid(key, raw);
    return raw;
  }

  static int positive(String key, int fallback) {
    String raw = value(key, Integer.toString(fallback));
    try {
      int number = Integer.parseInt(raw);
      if (number > 0) return number;
    } catch (NumberFormatException ignored) {
    }
    throw invalid(key, raw);
  }

  static double fraction(String key, double fallback) {
    String raw = value(key, Double.toString(fallback));
    try {
      double number = Double.parseDouble(raw);
      if (number > 0 && number < 1) return number;
    } catch (NumberFormatException ignored) {
    }
    throw invalid(key, raw);
  }

  static Path output() {
    return Paths.get(value("output", "target/symbpart"));
  }

  private static IllegalArgumentException invalid(String key, String raw) {
    return new IllegalArgumentException("Invalid symbpart." + key + " value '" + raw + "'");
  }
}
