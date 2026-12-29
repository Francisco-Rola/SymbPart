package thesis;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

final class MetisGraph {
  private final List<Map<Integer, Integer>> rows = new ArrayList<>();
  private final List<Integer> weights = new ArrayList<>();
  private int edges;

  MetisGraph(LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph) {
    for (GraphVertex vertex : graph.keySet()) {
      if (vertex.getVertexID() != rows.size() + 1)
        throw new IllegalArgumentException("Expected contiguous METIS vertex IDs");
      rows.add(new HashMap<>());
      weights.add(vertex.getVertexWeight());
    }
    // Each contribution is charged once, even when both directions are present.
    graph.forEach(
        (vertex, overlaps) -> {
          for (GraphEdge edge : overlaps) {
            int a = edge.getSrc(), b = edge.getDest();
            if (a != vertex.getVertexID() || b < 1 || b > rows.size())
              throw new IllegalArgumentException("Invalid edge " + a + " -> " + b);
            Map<Integer, Integer> row = rows.get(a - 1);
            if (!row.containsKey(b)) edges++;
            int total = Math.addExact(row.getOrDefault(b, 0), edge.getEdgeWeight());
            row.put(b, total);
            rows.get(b - 1).put(a, total);
          }
        });
  }

  int edgeCount() {
    return edges;
  }

  void write(Path file) {
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      try (BufferedWriter out = Files.newBufferedWriter(file)) {
        out.write(rows.size() + " " + edges + " 011\n");
        for (int i = 0; i < rows.size(); i++) {
          out.write(weights.get(i).toString());
          for (Map.Entry<Integer, Integer> edge : rows.get(i).entrySet())
            out.write(" " + edge.getKey() + " " + edge.getValue());
          out.write("\n");
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write " + file, e);
    }
  }
}
