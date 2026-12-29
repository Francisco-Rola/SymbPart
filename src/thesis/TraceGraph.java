package thesis;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** One undirected co-access per distinct key pair per transaction. */
final class TraceGraph {
  final Map<String, Integer> keys = new LinkedHashMap<>();
  private final List<Map<Integer, Integer>> neighbors = new ArrayList<>();
  private int edges;

  void add(String transaction) {
    Set<Integer> seen = new LinkedHashSet<>();
    for (String key : transaction.trim().split("\\s+")) {
      if (key.isEmpty()) throw new IllegalArgumentException("Empty trace row");
      int id =
          keys.computeIfAbsent(
              key,
              k -> {
                neighbors.add(new LinkedHashMap<>());
                return neighbors.size();
              });
      if (seen.contains(id)) continue;
      for (int other : seen) {
        int weight = neighbors.get(id - 1).merge(other, 1, Math::addExact);
        neighbors.get(other - 1).put(id, weight);
        if (weight == 1) edges++;
      }
      seen.add(id);
    }
  }

  void write(Path file) throws IOException {
    try (BufferedWriter out = Files.newBufferedWriter(file)) {
      out.write(keys.size() + " " + edges + " 001\n");
      for (Map<Integer, Integer> row : neighbors) {
        StringJoiner line = new StringJoiner(" ");
        row.forEach((key, weight) -> line.add(key + " " + weight));
        out.write(line.toString());
        out.newLine();
      }
    }
  }
}
