package thesis;

/** Inclusive bounds from the saved symbolic profiles. Key strides are part of the encoding. */
final class WorkloadSchema {
  private final int w;
  static final int KEY_STRIDE = 100_000;
  static final int item = 99999;
  static final int customer = 2999;
  static final int district = 9;

  static final int rubisItems = 99999;
  static final int rubisCategory = 9;
  static final int rubisUsers = 99999;
  static final int rubisRegion = 59;
  static final int rubisBid = 9;
  static final int rubisBuy = 9;
  static final int rubisComment = 9;

  private WorkloadSchema(int maxWarehouseId) {
    this.w = maxWarehouseId;
  }

  static WorkloadSchema tpcc(int warehouses) {
    if (warehouses < 1 || (long) warehouses * KEY_STRIDE > Integer.MAX_VALUE)
      throw new IllegalArgumentException(
          "Invalid warehouse count for 32-bit stock ranges: " + warehouses);
    return new WorkloadSchema(warehouses - 1);
  }

  static WorkloadSchema rubis() {
    return new WorkloadSchema(-1);
  }

  int upperBound(String name) {
    if (name.startsWith("olsupplywid") || name.equals("warehouseid")) {
      if (w < 0) throw new IllegalArgumentException("Warehouse variable in RUBiS profile");
      return w;
    }
    if (name.startsWith("oliid")) return item;
    switch (name) {
      case "districtid":
        return district;
      case "customerid":
      case "irorderid":
      case "ircustomerid":
        return customer;
      case "iroliid":
        return item;
      case "iritemid":
        return rubisItems;
      case "categoryId":
        return rubisCategory;
      case "iruserid":
        return rubisUsers;
      case "regionId":
        return rubisRegion;
      case "irbidid":
        return rubisBid;
      case "irbuyid":
        return rubisBuy;
      case "itemId":
        return rubisCategory * KEY_STRIDE + rubisItems;
      case "ircommentid":
        return rubisComment;
      case "fromId":
      case "toId":
        return rubisRegion * KEY_STRIDE + rubisUsers;
      default:
        throw new IllegalArgumentException("Unknown symbolic variable: " + name);
    }
  }

  int tableRange(int table) {
    switch (table) {
      case 1:
        return w < 0 ? upperBound("fromId") : w;
      case 3:
      case 5:
      case 6:
      case 7:
        return w * 100 + customer * 10_000 + district + (table == 7 ? 15_000 : 0);
      case 8:
        return item;
      case 9:
        return item + w * KEY_STRIDE;
      default:
        return -1;
    }
  }
}
