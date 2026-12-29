package thesis;

/** One positive residual overlap. Parallel overlaps are combined at export. */
public final class GraphEdge {
  private final int src, dest, weight;

  GraphEdge(int src, int dest, int weight) {
    if (src == dest || weight <= 0) throw new IllegalArgumentException("Invalid overlap");
    this.src = src;
    this.dest = dest;
    this.weight = weight;
  }

  public int getSrc() {
    return src;
  }

  public int getDest() {
    return dest;
  }

  public int getEdgeWeight() {
    return weight;
  }
}
