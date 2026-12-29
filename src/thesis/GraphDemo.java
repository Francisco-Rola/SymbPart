package thesis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;

/** Three profiles on one table, with partial overlaps and two earlier owners. */
final class GraphDemo {
  static LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> build(NewSplitter splitter) {
    LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> input = new LinkedHashMap<>();
    int[][] ranges = {{0, 4}, {3, 7}, {4, 9}};
    for (int[] range : ranges) {
      VertexSigma sigma = new VertexSigma(new HashSet<>(Collections.singleton("1->customerid")));
      VertexPhi phi = sigma.getRhos().values().iterator().next();
      phi.getPhi().put("customerid", new Pair<>(range[0], range[1]));
      input.put(new GraphVertex(sigma, input.size() + 1), new ArrayList<>());
    }
    splitter.metisFile = Settings.output().resolve("demo.txt").toFile();
    splitter.inputSplitFactor = 1;
    splitter.printFinalBreakdown = false;
    return splitter.splitGraph(input);
  }

  static void run() {
    build(new NewSplitter())
        .forEach(
            (vertex, edges) -> {
              System.out.println(
                  "Profile "
                      + vertex.getVertexID()
                      + " owns "
                      + vertex.getVertexWeight()
                      + " keys");
              for (GraphEdge edge : edges) {
                System.out.println(
                    "  shares " + edge.getEdgeWeight() + " with profile " + edge.getDest());
              }
            });
  }
}
