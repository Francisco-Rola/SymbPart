package thesis;

import java.util.*;

// class that represents a formula mapping to the data items present in a vertex
public class VertexSigma {
  // ordered hash map that stores the mapping between each vertex rho and its corresponding vertex
  // phi
  private LinkedHashMap<VertexRho, VertexPhi> rhos = new LinkedHashMap<>();

  // list of splits associated to a vertex
  private ArrayList<Split> splits = new ArrayList<>();

  // constructor for deep copy purpose
  public VertexSigma(VertexSigma sigma) {
    this.rhos = new LinkedHashMap<>();
    for (Map.Entry<VertexRho, VertexPhi> rhoPhi : sigma.getRhos().entrySet()) {
      VertexRho rhoCopy = new VertexRho(rhoPhi.getKey());
      VertexPhi phiCopy = new VertexPhi(rhoPhi.getValue());
      this.rhos.put(rhoCopy, phiCopy);
    }
    for (Split split : sigma.getSplits()) {
      Split splitCopy =
          new Split(split.getSplitParam(), split.getLowerBound(), split.getUpperBound());
      this.splits.add(splitCopy);
    }
  }

  // default constructor for vertex sigma, built from a set of rho strings given by SE
  public VertexSigma(HashSet<String> rhos) {
    this(rhos, WorkloadSchema.tpcc(1));
  }

  VertexSigma(HashSet<String> rhos, WorkloadSchema schema) {
    java.util.Map<String, VertexRho> seen = new java.util.HashMap<>();
    for (String raw : rhos) {
      String normalized = ProfileNormalizer.normalize(raw);
      if (normalized == null) continue;
      VertexRho existing = seen.get(normalized);
      if (existing != null) {
        existing.setValue();
        continue;
      }
      VertexRho rho = new VertexRho(normalized);
      seen.put(normalized, rho);
      this.rhos.put(rho, new VertexPhi(rho.getVariables(), schema));
    }
  }

  // method that adds a split to this vertex
  public void addSplit(Split split) {
    splits.add(split);
  }

  // method that returns splits for vertex
  public ArrayList<Split> getSplits() {
    return this.splits;
  }

  public VertexPhi getPhi(VertexRho rho) {
    return rhos.get(rho);
  }

  // getter for the map between rhos and phis
  public LinkedHashMap<VertexRho, VertexPhi> getRhos() {
    return this.rhos;
  }

  // check whether VertexSigma contains a given key
  public void printSigma() {
    for (Map.Entry<VertexRho, VertexPhi> entry : rhos.entrySet()) {
      if (!entry.getKey().isRemote()) {
        entry.getKey().printRho();
        entry.getValue().printPhi();
      }
    }
  }

  @Override
  public int hashCode() {
    final int prime = 31;
    int result = 1;
    result = prime * result + ((rhos == null) ? 0 : rhos.hashCode());
    result = prime * result + ((splits == null) ? 0 : splits.hashCode());
    return result;
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    VertexSigma other = (VertexSigma) obj;
    if (rhos == null) {
      if (other.rhos != null) return false;
    } else if (!rhos.equals(other.rhos)) return false;
    if (splits == null) {
      if (other.splits != null) return false;
    } else if (!splits.equals(other.splits)) return false;
    return true;
  }
}
