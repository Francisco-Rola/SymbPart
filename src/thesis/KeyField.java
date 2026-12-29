package thesis;

final class KeyField {
  /** Compact keys use a letter followed by decimal digits, e.g. w2d10c50. */
  static int read(String key, char feature) {
    int start = key.indexOf(feature) + 1;
    if (start == 0) return -1;
    int end = start;
    while (end < key.length() && Character.isDigit(key.charAt(end))) end++;
    if (start == end) throw new IllegalArgumentException("Invalid feature in " + key);
    return Integer.parseInt(key.substring(start, end));
  }
}
