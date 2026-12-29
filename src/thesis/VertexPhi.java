package thesis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

// class that represents the constrains on each variable in SE formulas
public class VertexPhi {
  // set of variables and its ranges
  private HashMap<String, Pair<Integer, Integer>> variables = null;

  // scale factor for TPC -C
  public VertexPhi(VertexPhi vertexPhi) {
    this.variables = new HashMap<>();
    for (Map.Entry<String, Pair<Integer, Integer>> entry : vertexPhi.getPhi().entrySet()) {
      String newVar = new String(entry.getKey());
      Pair<Integer, Integer> newRanges =
          new Pair<Integer, Integer>(entry.getValue().getKey(), entry.getValue().getValue());
      this.variables.put(newVar, newRanges);
    }
  }

  // default constructor for vertex phi
  public VertexPhi(HashSet<String> names) {
    this(names, WorkloadSchema.tpcc(1));
  }

  VertexPhi(HashSet<String> names, WorkloadSchema schema) {
    variables = new HashMap<>();
    for (String name : names) variables.put(name, new Pair<>(0, schema.upperBound(name)));
  }

  public HashMap<String, Pair<Integer, Integer>> getPhi() {
    return this.variables;
  }

  // method that returns vertex phi as a set of conjunctions comprising all its variables and ranges
  public String getPhiAsString() {
    if (variables.isEmpty()) return "true";
    String phi = "";
    for (Map.Entry<String, Pair<Integer, Integer>> entry : variables.entrySet()) {
      phi +=
          entry.getValue().getKey()
              + " <= "
              + entry.getKey()
              + " <= "
              + entry.getValue().getValue()
              + " && ";
    }
    phi = phi.substring(0, phi.length() - 4);
    return phi;
  }

  // method that returns vertex phi as a sring that groups variables and its ranges in a string list
  public String getPhiAsGroup() {
    String phiQuery = "";
    // find each phi associated wit the rho
    for (Map.Entry<String, Pair<Integer, Integer>> phiEntry : this.variables.entrySet()) {
      phiQuery +=
          "{"
              + phiEntry.getKey()
              + ", "
              + phiEntry.getValue().getKey()
              + ", "
              + phiEntry.getValue().getValue()
              + "} ,";
    }
    phiQuery = phiQuery.substring(0, phiQuery.length() - 2);
    return phiQuery;
  }

  // schema helper, obtain table max range for vertex splitting purposes
  public static boolean checkTableReplicated(int tableNo) {
    return tableNo == 8;
  }

  public void printPhi() {
    for (Map.Entry<String, Pair<Integer, Integer>> entry : this.getPhi().entrySet()) {
      System.out.println(
          "("
              + entry.getKey()
              + ", "
              + entry.getValue().getKey()
              + ", "
              + entry.getValue().getValue()
              + ")");
    }
  }

  // automatically generated hash code for vertex phi
  @Override
  public int hashCode() {
    final int prime = 31;
    int result = 1;
    result = prime * result + ((variables == null) ? 0 : variables.hashCode());
    return result;
  }

  // automatically generated equals for vertex phi
  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    VertexPhi other = (VertexPhi) obj;
    if (variables == null) {
      if (other.variables != null) return false;
    } else if (!variables.equals(other.variables)) return false;
    return true;
  }
}
