package thesis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Builds one plan from saved symbolic execution profiles. */
public class GraphBuilder {
  private final WorkloadSchema schema;
  private final int partitions;
  private final String[] files;

  private GraphBuilder(WorkloadSchema schema, int partitions, String directory, String... files) {
    if (partitions < 2) throw new IllegalArgumentException("METIS needs at least two partitions");
    this.schema = schema;
    this.partitions = partitions;
    this.files = files;
    java.nio.file.Path root =
        java.nio.file.Paths.get(Settings.value("profiles", "profiles"), directory);
    for (int i = 0; i < files.length; i++) files[i] = root.resolve(files[i]).toString();
  }

  static GraphBuilder tpcc(int warehouses, int partitions) {
    return new GraphBuilder(
        WorkloadSchema.tpcc(warehouses),
        partitions,
        "tpcc",
        "payment_new.txt",
        "order_new.txt",
        "delivery_new.txt",
        "order_status_experiment.txt",
        "stock_level_experiment.txt");
  }

  static GraphBuilder rubis(int partitions) {
    return new GraphBuilder(
        WorkloadSchema.rubis(),
        partitions,
        "rubis",
        "registeruser_experiment.txt",
        "registeritem_experiment.txt",
        "storebuy_experiment.txt",
        "storebid_experiment.txt",
        "storecomment_experiment.txt");
  }

  Partitioner plan() {
    NewSplitter splitter = new NewSplitter(schema, partitions);
    SEParser parser;
    long start = System.nanoTime();
    try {
      parser = new SEParser(files);
    } catch (IOException e) {
      throw new UncheckedIOException("Failed to load symbolic profiles", e);
    }
    LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> input = new LinkedHashMap<>();
    for (Vertex v : parser.getVertices()) {
      input.put(
          new GraphVertex(new VertexSigma(v.getRhos(), schema), v.getTxProfile()),
          new ArrayList<>());
    }
    if (input.isEmpty()) throw new IllegalStateException("No symbolic profiles found");
    splitter.liveProfiling = true;
    LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> split = splitter.splitGraph(input);
    // METIS row i describes split vertex i, not the original transaction profile.
    Partitioner result = new Partitioner(split, partitions);
    result.partitionGraph(splitter.metisFile.toPath());
    System.out.println("Total planning time (ms): " + (System.nanoTime() - start) / 1_000_000);
    return result;
  }
}
