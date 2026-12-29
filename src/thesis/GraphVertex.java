package thesis;


// class that represents a graph vertex
public class GraphVertex {
  // vertex ID
  private int vertexID = 0;
  // number of data items stored in the vertex
  private int vertexWeight = 0;
  // transaction profile that generated this vertex originally, inheried from parent in case of
  // splitting
  private int txProfile;
  // formulas that represent the data items in this vertex
  private VertexSigma sigma;

  // default constructor for a graph vertex
  public GraphVertex(VertexSigma sigma, int txProfile) {
    this.sigma = sigma;
    this.txProfile = txProfile;
  }

  // constructor with ID
  public GraphVertex(VertexSigma sigma, int txProfile, int id) {
    this.sigma = sigma;
    this.txProfile = txProfile;
    this.vertexID = id;
  }

  // getter for transaction profile
  public int getTxProfile() {
    return this.txProfile;
  }

  // getter for transaction profile
  public int getVertexID() {
    return this.vertexID;
  }

  // getter for vertex weeight
  public int getVertexWeight() {
    return this.vertexWeight;
  }

  // getter for vertex sigma
  public VertexSigma getSigma() {
    return sigma;
  }

  void setVertexWeight(int weight) {
    vertexWeight = Math.max(0, weight);
  }

  // debug and presentation print
  public void printVertex() {
    System.out.println("--------------------------");
    System.out.println("Printing vertex id: " + this.vertexID);
    System.out.println("Vertex weight: " + this.vertexWeight);
    this.sigma.printSigma();
    System.out.println("--------------------------");
  }

  @Override
  public int hashCode() {
    // Splitting and counting mutate other fields while this object is a map key.
    return 31 * txProfile + vertexID;
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    GraphVertex other = (GraphVertex) obj;
    if (sigma == null) {
      if (other.sigma != null) return false;
    } else if (!sigma.equals(other.sigma)) return false;
    if (txProfile != other.txProfile) return false;
    if (vertexID != other.vertexID) return false;
    if (vertexWeight != other.vertexWeight) return false;
    return true;
  }
}
