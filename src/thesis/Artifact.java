package thesis;

/** Command-line entry point. Numeric selectors preserve the archived experiment settings. */
public final class Artifact {
  private static final String USAGE =
      "Expected: demo | plan tpcc <warehouses> <parts> | "
          + "plan rubis <parts> | 1 <1|2> <1..7> | 2 <1|2> <1..3> <node>";

  private Artifact() {}

  public static void main(String[] args) {
    if (args.length == 0 || "--help".equals(args[0])) {
      System.out.println(USAGE);
      return;
    }
    if ("demo".equals(args[0]) && args.length == 1) {
      GraphDemo.run();
      return;
    }
    if ("plan".equals(args[0])) {
      if (args.length == 4 && "tpcc".equals(args[1])) {
        GraphBuilder.tpcc(positive(args[2]), parts(args[3])).plan();
      } else if (args.length == 3 && "rubis".equals(args[1])) {
        GraphBuilder.rubis(parts(args[2])).plan();
      } else throw new IllegalArgumentException(USAGE);
      return;
    }
    if (args.length < 3) throw new IllegalArgumentException(USAGE);
    int system = positive(args[1]);
    int workload = positive(args[2]);
    if (system > 2) throw new IllegalArgumentException(USAGE);
    if ("1".equals(args[0]) && args.length == 3 && workload <= 7) {
      legacyPlan(system, workload);
    } else if ("2".equals(args[0]) && args.length == 4 && workload <= 3) {
      new TPCC(system, workload, Integer.parseInt(args[3]));
    } else throw new IllegalArgumentException(USAGE);
  }

  private static int positive(String token) {
    int n = Integer.parseInt(token);
    if (n <= 0) throw new IllegalArgumentException(USAGE);
    return n;
  }

  private static int parts(String token) {
    int n = positive(token);
    if (n < 2) throw new IllegalArgumentException("METIS requires at least two partitions");
    return n;
  }

  private static void legacyPlan(int system, int workload) {
    if (workload == 7) {
      if (system == 1) GraphBuilder.rubis(2).plan();
      else Schism.rubis(2);
      return;
    }
    int i = workload - 1;
    if (system == 1) {
      int[] maxWarehouseId = {19, 9, 9, 9, 9, 99};
      int[] partitions = {2, 2, 5, 10, 20, 2};
      GraphBuilder.tpcc(maxWarehouseId[i] + 1, partitions[i]).plan();
    } else {
      int[] maxWarehouseId = {0, 1, 0, 9, 9, 0};
      int[] partitions = {2, 2, 5, 2, 5, 10};
      Schism.tpcc(maxWarehouseId[i], partitions[i]);
    }
  }
}
