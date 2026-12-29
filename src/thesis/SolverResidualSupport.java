package thesis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Projected counting with the same first-owner order as the bitmap splitter. */
final class SolverResidualSupport {
  private static final class Owner {
    final GraphVertex vertex;
    final Pair<VertexRho, VertexPhi> access;

    Owner(GraphVertex vertex, Pair<VertexRho, VertexPhi> access) {
      this.vertex = vertex;
      this.access = access;
    }
  }

  private final Map<String, List<Owner>> tables = new HashMap<>();
  private final ProjectedCounter counter = new ProjectedCounter();

  boolean intersects(Pair<VertexRho, VertexPhi> a, Pair<VertexRho, VertexPhi> b) {
    return counter.intersects(a, b);
  }

  void addVertex(
      GraphVertex vertex,
      LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph,
      boolean replication) {
    ArrayList<GraphEdge> edges = new ArrayList<>();
    int weight = 0;
    Map<String, List<Pair<VertexRho, VertexPhi>>> seen = new HashMap<>();
    for (Map.Entry<VertexRho, VertexPhi> row : vertex.getSigma().getRhos().entrySet()) {
      VertexRho rho = row.getKey();
      String table = rho.getTable();
      Pair<VertexRho, VertexPhi> access = new Pair<>(rho, row.getValue());
      int total = counter.count(access, Collections.emptyList());
      List<Pair<VertexRho, VertexPhi>> earlier =
          seen.computeIfAbsent(table, key -> new ArrayList<>());
      List<Pair<VertexRho, VertexPhi>> prefix = new ArrayList<>();
      for (Pair<VertexRho, VertexPhi> previous : earlier) {
        if (intersects(access, previous)) prefix.add(previous);
      }
      int charged = prefix.isEmpty() ? 0 : Math.min(total, counter.count(access, prefix));
      earlier.add(access);
      if (total > charged
          && !(replication && VertexPhi.checkTableReplicated(Integer.parseInt(table)))) {
        List<Owner> owners = tables.computeIfAbsent(table, key -> new ArrayList<>());
        for (Owner owner : owners) {
          if (owner.vertex == vertex || !intersects(access, owner.access)) continue;
          prefix.add(owner.access);
          // Count the union up to this owner. Only its increase can be charged.
          // Independent estimates may not be monotone, so clamp to the remaining budget.
          int covered = Math.min(total, counter.count(access, prefix));
          if (covered <= charged) continue;
          edges.add(
              new GraphEdge(vertex.getVertexID(), owner.vertex.getVertexID(), covered - charged));
          charged = covered;
          if (charged == total) break;
        }
        if (charged < total) owners.add(new Owner(vertex, access));
      }
      rho.setNoItems(total - charged);
      if (total == charged) rho.setRemote();
      weight = Math.addExact(weight, total - charged);
    }
    vertex.setVertexWeight(weight);
    graph.put(vertex, edges);
  }
}
