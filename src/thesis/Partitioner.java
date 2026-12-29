package thesis;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Translate METIS rows back to the corresponding split vertices. */
public class Partitioner {
  private final LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph;
  private final int partitions;
  private final LinkedHashMap<Integer, LinkedHashMap<Split, Integer>> splitRules =
      new LinkedHashMap<>();

  Partitioner(LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph, int partitions) {
    this.graph = graph;
    this.partitions = partitions;
  }

  void partitionGraph(Path input) {
    Path report = input.resolveSibling("vertices.tsv");
    try {
      java.nio.file.Files.deleteIfExists(report);
      List<String> rows = MetisRunner.partition(input, partitions, graph.size(), true);
      readAssignments(rows);
      java.nio.file.Files.write(report, describe(rows));
    } catch (java.io.IOException failure) {
      throw new java.io.UncheckedIOException("Cannot write " + report, failure);
    }
  }

  // Keep the entire conjunction for each split vertex, including profiles with no splits.
  List<String> describe(List<String> rows) {
    List<String> lines = new ArrayList<>();
    lines.add("vertex\tprofile\tweight\tpartition\tbounds");
    for (GraphVertex vertex : graph.keySet()) {
      java.util.StringJoiner bounds = new java.util.StringJoiner(" AND ");
      for (Split split : vertex.getSigma().getSplits())
        bounds.add(
            split.getSplitParam()
                + "=["
                + split.getLowerBound()
                + ","
                + split.getUpperBound()
                + "]");
      int id = vertex.getVertexID();
      lines.add(
          id
              + "\t"
              + vertex.getTxProfile()
              + "\t"
              + vertex.getVertexWeight()
              + "\t"
              + rows.get(id - 1).trim()
              + "\t"
              + bounds);
    }
    return lines;
  }

  void readAssignments(List<String> rows) {
    if (rows.size() != graph.size())
      throw new IllegalArgumentException(
          "Expected " + graph.size() + " METIS rows, got " + rows.size());
    LinkedHashMap<Integer, LinkedHashMap<Split, Integer>> rules = new LinkedHashMap<>();
    int index = 0;
    for (GraphVertex vertex : graph.keySet()) {
      int part = Integer.parseInt(rows.get(index).trim());
      if (vertex.getVertexID() != ++index || part < 0 || part >= partitions) {
        throw new IllegalArgumentException("Invalid METIS assignment at row " + index);
      }
      for (Split split : vertex.getSigma().getSplits()) {
        rules.computeIfAbsent(vertex.getTxProfile(), key -> new LinkedHashMap<>()).put(split, part);
      }
    }
    splitRules.clear();
    splitRules.putAll(rules);
  }

  public LinkedHashMap<Integer, LinkedHashMap<Split, Integer>> getPartLogic() {
    return splitRules;
  }
}
