package thesis;

/** Translate the archived symbolic executor's site IDs into planner variables. */
final class ProfileNormalizer {
  private ProfileNormalizer() {}

  // Index accesses and unsupported indirect reads were excluded in the original model.
  static String normalize(String rho) {
    // skip indexes
    if (Integer.parseInt(rho.substring(0, rho.indexOf(">") - 1)) > 9) return null;
    // remove underscores from each rho variable
    String rhoUpdated = rho.replaceAll("_", "");
    // remove brackets from rho variables
    rhoUpdated = rhoUpdated.replaceAll("[\\[\\]]", "");
    // translate indirect reads into variables
    if (rhoUpdated.contains("GET")) {

      // TPC C
      if (rhoUpdated.contains("Tpcc")) {

        // table 7 indirect read, new order
        if (rhoUpdated.startsWith("7->") && rhoUpdated.contains("Tpcc:79")) {
          rhoUpdated = rhoUpdated.replaceAll("GET-0@Tpcc:79", "irorderid");
        }
        // table 7 indirect read, stock level
        else if (rhoUpdated.startsWith("7->") && rhoUpdated.contains("->10")) {
          if (rhoUpdated.contains(" - "))
            rhoUpdated = rhoUpdated.replaceAll("\\(GET(.*?)-(\\s\\d+?)\\)", "irorderid");
          else rhoUpdated = rhoUpdated.replaceAll("\\(GET(.*?)->10\\)", "(irorderid");
        }
        // table 7 indirect read, order status
        else if (rhoUpdated.startsWith("7->") && rhoUpdated.contains("->0"))
          rhoUpdated =
              rhoUpdated.replaceAll("\\(GET(.*?)->0\\)\\s\\*\\s1000000", "(irorderid * 1000000");

        // table 7 indirect read, delivery
        else if (rhoUpdated.startsWith("7->"))
          rhoUpdated = rhoUpdated.replaceAll("\\(GET(.*?)->1\\)", "(irorderid");
        // table 5 indirect read, new order
        else if (rhoUpdated.startsWith("5->") && rhoUpdated.contains("->10"))
          rhoUpdated = rhoUpdated.replaceAll("GET(.*?)->10\\)", "irorderid");
        // table 5 indirect reads, delivery
        else if (rhoUpdated.startsWith("5->") && rhoUpdated.contains("->1"))
          rhoUpdated = rhoUpdated.replaceAll("GET(.*?)->1\\)", "irorderid");
        // table 5 indirect reads, delivery v2
        else if (rhoUpdated.startsWith("5->"))
          rhoUpdated = rhoUpdated.replaceAll("\\(GET(.*?)\\s", "(irorderid");
        // table 6 indirect reads, new order
        else if (rhoUpdated.startsWith("6->") && rhoUpdated.contains("->10"))
          rhoUpdated = rhoUpdated.replaceAll("GET(.*?)->10\\)", "irorderid");
        // table 6 indirect read, order status
        else if (rhoUpdated.startsWith("6->") && rhoUpdated.contains("->0"))
          rhoUpdated = rhoUpdated.replaceAll("\\(GET(.*?)->0\\)", "(irorderid");
        // table 6 indirect reads, delivery
        else if (rhoUpdated.startsWith("6->"))
          rhoUpdated = rhoUpdated.replaceAll("\\(GET(.*?)->1\\)", "(irorderid");
        // delivery table 3 indirect reads
        else if (rhoUpdated.startsWith("3->"))
          rhoUpdated = rhoUpdated.replaceAll("GET(.*?)->3\\)", "ircustomerid");
        // delivery table 9 indirect reads
        else if (rhoUpdated.startsWith("9->"))
          rhoUpdated = rhoUpdated.replaceAll("GET(.*?)->4\\)", "iroliid");
      }
      // regiteritem rubis
      else if (rhoUpdated.startsWith("2->")) {
        rhoUpdated = rhoUpdated.replaceAll("GET(.*?)categoryId->2\\)", "iritemid");
      }
      // registeruser rubis
      else if (rhoUpdated.startsWith("1->")) {
        rhoUpdated = rhoUpdated.replaceAll("GET(.*?)regionId->2\\)", "iruserid");
      } else if (rhoUpdated.startsWith("5->")) {
        rhoUpdated = rhoUpdated.replaceAll("GET(.*?)Rubis\\:157", "irbidid");
      } else if (rhoUpdated.startsWith("6->")) {
        rhoUpdated = rhoUpdated.replaceAll("GET(.*?)Rubis\\:106", "irbuyid");
      } else if (rhoUpdated.startsWith("7->")) {
        rhoUpdated = rhoUpdated.replaceAll("GET(.*?)Rubis\\:199", "ircommentid");
      } else {
        return null;
      }
    }

    // fix table 9 structure
    if (rhoUpdated.startsWith("9->")) {
      rhoUpdated =
          rhoUpdated.replaceAll("warehouseid", "(warehouseid * " + WorkloadSchema.KEY_STRIDE + ")");
      if (rhoUpdated.contains("(ol")) rhoUpdated = rhoUpdated.replaceAll("\\(ol", "ol");
      else rhoUpdated = rhoUpdated.replaceAll("\\(irol", "irol");
      rhoUpdated = rhoUpdated.replaceAll(" \\* 100\\)", "");
    }

    return rhoUpdated;
  }
}
