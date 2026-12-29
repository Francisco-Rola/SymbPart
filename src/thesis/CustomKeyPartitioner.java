package thesis;

import org.infinispan.distribution.ch.KeyPartitioner;

/** Archived deployment rules. These do not load a newly computed METIS plan. */
public final class CustomKeyPartitioner implements KeyPartitioner {
  private final int system;
  private final int experiment;

  public CustomKeyPartitioner(int system, int experiment) {
    if (system < 1 || system > 2 || experiment < 1 || experiment > 3)
      throw new IllegalArgumentException("Invalid TPC-C routing selector");
    this.system = system;
    this.experiment = experiment;
  }

  int nodes() {
    return experiment == 3 ? 5 : 2;
  }

  void validateNode(int node) {
    if (node < 0 || node >= nodes())
      throw new IllegalArgumentException("Expected node ID 0.." + (nodes() - 1));
  }

  @Override
  public int getSegment(Object key) {
    String text = key.toString();
    if (text.startsWith("8")) return 0;
    char field = experiment == 2 ? 'w' : 'd';
    if (text.indexOf(field) < 0) return system == 1 ? 0 : Math.abs(text.hashCode() % nodes());
    int id = KeyField.read(text, field);
    if (experiment == 2) return id == 1 ? 0 : 1;
    if (experiment == 1) return id <= 5 ? 0 : 1;
    if (id > 10) return 0;
    // The archived Schism rule groups district 9 with districts 7 and 8.
    if (system == 2 && id == 9) return 3;
    return Math.max(0, id - 1) / 2;
  }
}
