package thesis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;

public class TPCCWorkloadGenerator {
  private final WorkloadRandom random = new WorkloadRandom();

  // scaling factors
  private final int w;
  private static final int d = WorkloadSchema.district;
  private static final int id = WorkloadSchema.item;
  private static final int c = WorkloadSchema.customer;

  // current partition for tx
  private long currentPart = -1;

  // no LOCAL transactions (single part)
  private int local = 0;
  // no REMOTE transactions (multi part)
  private int remote = 0;

  // TPCC remote map
  private final HashMap<Integer, Integer> remotesTPCC = new HashMap<>();

  // num parts
  private int parts;

  // constructor that receives scaling parameters
  public TPCCWorkloadGenerator(int w) {
    this.w = w + 1;
  }

  // workload generator for Schism
  String nextTransaction() {
    StringBuilder traceLine = new StringBuilder();

    int randomNum = random.nextInt(0, 100);

    if (randomNum < 44) {

      long randW = (w == 1 ? 0 : random.nextInt(0, w));

      long supplyW = randW;
      long randSupplyW = random.nextInt(0, 100);

      if (w > 1 && randSupplyW == 50) {
        while (supplyW == randW) supplyW = random.nextInt(0, w);
      }
      traceLine.append("w" + randW);

      long randD = random.nextInt(0, d);
      traceLine.append(" w" + randW + "d" + randD);

      long randC = random.nextInt(0, c);
      traceLine.append(" w" + randW + "d" + randD + "c" + randC);

      long randO = random.nextInt(0, c);
      traceLine.append(" w" + randW + "d" + randD + "o" + randO);
      traceLine.append(" w" + randW + "d" + randD + "no" + randO);

      long randNoItems = random.nextInt(4, 15);

      HashSet<Long> generatedItems = new HashSet<>();
      for (int i = 0; i < randNoItems; i++) {

        long randItem = random.nextInt(0, id);
        while (generatedItems.contains(randItem)) {
          randItem = random.nextInt(0, id);
        }
        generatedItems.add(randItem);

        traceLine.append(" w" + supplyW + "i" + randItem);

        traceLine.append(" w" + randW + "d" + randD + "o" + randO + "l" + i);
      }

    } else if (randomNum < 87) {

      int localCustomer = random.nextInt(0, 100);
      if (localCustomer <= 84) {

        int randW = (w == 1 ? 0 : random.nextInt(0, w));
        traceLine.append("w" + randW);

        int randD = random.nextInt(0, d);
        traceLine.append(" w" + randW + "d" + randD);

        int randC = random.nextInt(0, c);
        traceLine.append(" w" + randW + "d" + randD + "c" + randC);

        traceLine.append(" w" + randW + "d" + randD + "h" + randC);
      } else {

        int randW = (w == 1 ? 0 : random.nextInt(0, w));

        int randW2 = randW;
        if (w > 1) {
          while (randW == randW2) {
            randW2 = (w == 1 ? 0 : random.nextInt(0, w));
          }
        }
        traceLine.append("w" + randW);

        int randD = random.nextInt(0, d);
        traceLine.append(" w" + randW + "d" + randD);

        int randC = random.nextInt(0, c);
        traceLine.append(" w" + randW2 + "d" + randD + "c" + randC);

        traceLine.append(" w" + randW2 + "d" + randD + "h" + randC);
      }

    } else if (randomNum < 91) {

      long randW = (w == 1 ? 0 : random.nextInt(0, w));
      traceLine.append("w" + randW);

      for (long i = 0; i < d; i++) {

        long randC = random.nextInt(0, c);
        traceLine.append(" w" + randW + "d" + i + "c" + randC);

        long order = random.nextInt(0, c);
        traceLine.append(" w" + randW + "d" + i + "o" + order);
        traceLine.append(" w" + randW + "d" + i + "no" + order);

        long randNoItems = random.nextInt(4, 15);

        for (long j = 0; j < randNoItems; j++) {

          traceLine.append(" w" + randW + "d" + i + "o" + order + "l" + j);
        }
      }

    } else if (randomNum < 95) {

      long randW = (w == 1 ? 0 : random.nextInt(0, w));

      long randD = random.nextInt(0, d);

      long randC = random.nextInt(0, c);
      traceLine.append("w" + randW + "d" + randD + "c" + randC);

      traceLine.append(" w" + randW + "d" + randD + "o" + randC);

      long randNoItems = random.nextInt(4, 15);
      for (int i = 0; i < randNoItems; i++) {

        traceLine.append(" w" + randW + "d" + randD + "o" + randC + "l" + i);
      }

    } else {

      HashSet<Long> generatedOrders = new HashSet<>();
      HashSet<Long> generatedItems = new HashSet<>();

      long randW = (w == 1 ? 0 : random.nextInt(0, w));

      long randD = random.nextInt(0, d);
      traceLine.append("w" + randW + "d" + randD);
      for (long i = 0; i < 20; i++) {

        long randO = random.nextInt(0, c);
        while (generatedOrders.contains(randO)) {
          randO = random.nextInt(0, c);
        }
        generatedOrders.add(randO);
        long randNoItems = random.nextInt(4, 15);
        for (long j = 0; j < randNoItems; j++) {

          traceLine.append(" w" + randW + "d" + randD + "o" + randO + "l" + j);

          long randItem = random.nextInt(0, id);
          while (generatedItems.contains(randItem)) {
            randItem = random.nextInt(0, id);
          }
          generatedItems.add(randItem);

          traceLine.append(" w" + randW + "i" + randItem);
        }
      }
    }

    return traceLine.toString();
  }

  public void evaluateCatalystTPCC(
      int noTxs, int noP, LinkedHashMap<Integer, LinkedHashMap<Split, Integer>> logic) {
    this.parts = noP;
    local = remote = 0;
    currentPart = -1;
    remotesTPCC.clear();
    // printout test parameters
    System.out.println("NO warehouses: " + w);
    System.out.println("NO parts: " + parts);
    // number of txs generated
    int generatedTxs = 0;
    // reset counters
    local = 0;
    remote = 0;
    // generate txs until desired number
    while (generatedTxs < noTxs) {
      // part for current tx
      currentPart = -1;
      // feature list for each
      ArrayList<Pair<String, Integer>> features;
      HashMap<String, Integer> featureMap;
      // increase no generated txs
      generatedTxs++;
      // boolean variable to stop if remote tx is found
      boolean stop = false;
      // roll the dice to know which tx to generate
      int randomNum = random.nextInt(0, 100);
      // new order txs
      if (randomNum < 44) {
        System.out.println("Generated a new order");
        long randW = (w == 1 ? 0 : random.nextInt(0, w));
        long randD = random.nextInt(0, d);
        long randC = random.nextInt(0, c);
        // generate random warehouse 1
        long warehouseKey = randW;
        Pair<String, Integer> warehouseFeature =
            new Pair<String, Integer>("warehouseid", (int) randW);
        features = new ArrayList<>();
        features.add(warehouseFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(2, noP, warehouseKey, 1, featureMap, logic)) continue;
        // initially supply warehouse is the same
        long supplyW = warehouseKey;
        // 1% of new orders should have remote supply warehouse
        int randSupplyW = random.nextInt(0, 100);
        // generate 1% remote new orders
        if (w > 1 && randSupplyW == 50) {
          while (supplyW == randW) supplyW = random.nextInt(0, w);
        }
        // generate random district 2
        long districtKey = randD + (randW * 100);
        Pair<String, Integer> districtFeature =
            new Pair<String, Integer>("districtid", (int) randD);
        features = new ArrayList<>();
        features.add(warehouseFeature);
        features.add(districtFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(2, noP, districtKey, 2, featureMap, logic)) continue;
        // generate random customer 3
        long customerKey = randD + (randW * 100) + (randC * 10000);
        Pair<String, Integer> customerFeature =
            new Pair<String, Integer>("customerid", (int) randC);
        features = new ArrayList<>();
        features.add(warehouseFeature);
        features.add(districtFeature);
        features.add(customerFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(2, noP, customerKey, 3, featureMap, logic)) continue;
        // generate random order 5
        long randO = random.nextInt(0, c);
        long orderKey = randD + (randW * 100) + (randO * 10000);
        Pair<String, Integer> orderFeature = new Pair<String, Integer>("orderid", (int) randC);
        features = new ArrayList<>();
        features.add(warehouseFeature);
        features.add(districtFeature);
        features.add(orderFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(2, noP, orderKey, 5, featureMap, logic)) continue;
        // generate random new order 6
        long newOrderKey = randD + (randW * 100) + (randO * 10000);
        if (!checkPart(2, noP, newOrderKey, 6, featureMap, logic)) continue;
        // generate number of items in order, between 5 and 15
        long randNoItems = random.nextInt(4, 15);
        // iterate over the the order items
        for (int i = 0; i < randNoItems; i++) {
          // generate a random item 8
          long randItem = random.nextInt(0, id);
          long itemKey = randItem;
          Pair<String, Integer> itemFeature = new Pair<String, Integer>("oliid", (int) randItem);
          features = new ArrayList<>();
          features.add(itemFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(2, noP, itemKey, 8, featureMap, logic)) {
            stop = true;
            break;
          }
          // generate a order line warehouse key 9
          long orderLineWKey = (supplyW * 100000) + randItem;
          Pair<String, Integer> supplyWFeature =
              new Pair<String, Integer>("warehouseid", (int) supplyW);
          features = new ArrayList<>();
          features.add(supplyWFeature);
          features.add(itemFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(2, noP, orderLineWKey, 9, featureMap, logic)) {
            stop = true;
            break;
          }
          // generate order line key 7
          long orderLineKey = Long.valueOf(randD + (randW * 100) + (randO * 1000000) + (i * 10000));
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          features.add(orderFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(2, noP, orderLineKey, 7, featureMap, logic)) {
            stop = true;
            break;
          }
        }
        if (!stop) local++;
      }
      // payment txs
      else if (randomNum < 87) {
        System.out.println("Generated a payment");
        // 85% of payments the customer belongs to local warehouse
        long localCustomer = random.nextInt(0, 100);
        if (localCustomer <= 84) {
          long randW = (w == 1 ? 0 : random.nextInt(0, w));
          long randD = random.nextInt(0, d);
          long randC = random.nextInt(0, c);
          // generate random warehouse 1
          long warehouseKey = randW;
          Pair<String, Integer> warehouseFeature =
              new Pair<String, Integer>("warehouseid", (int) randW);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, warehouseKey, 1, featureMap, logic)) continue;
          // generate random district 2
          long districtKey = randD + (randW * 100);
          Pair<String, Integer> districtFeature =
              new Pair<String, Integer>("districtid", (int) randD);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, districtKey, 2, featureMap, logic)) continue;
          // generate random customer 3
          long customerKey = randD + (randW * 100) + (randC * 10000);
          Pair<String, Integer> customerFeature =
              new Pair<String, Integer>("customerid", (int) randC);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          features.add(customerFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, customerKey, 3, featureMap, logic)) continue;
          // generate history 4
          long historyKey = randD + (randW * 100) + (randC * 10000);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          features.add(customerFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, historyKey, 4, featureMap, logic)) continue;
          local++;
        } else {
          // generate random warehouse 1.1
          long randW = (w == 1 ? 0 : random.nextInt(0, w));
          long randD = random.nextInt(0, d);
          long randC = random.nextInt(0, c);
          // generate random warehouse 1.2, different from randW
          long randW2 = randW;
          if (w > 1) {
            while (randW == randW2) {
              randW2 = (w == 1 ? 0 : random.nextInt(0, w));
            }
          }
          long warehouseKey = randW;
          Pair<String, Integer> warehouseFeature =
              new Pair<String, Integer>("warehouseid", (int) randW);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, warehouseKey, 1, featureMap, logic)) continue;
          // generate random district 2
          long districtKey = randD + (randW * 100);
          Pair<String, Integer> districtFeature =
              new Pair<String, Integer>("districtid", (int) randD);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, districtKey, 2, featureMap, logic)) continue;
          // generate random customer 3, on a potentially remote warehouse
          long customerKey = randD + (randW2 * 100) + (randC * 10000);
          warehouseFeature = new Pair<String, Integer>("warehouseid", (int) randW2);
          Pair<String, Integer> customerFeature =
              new Pair<String, Integer>("customerid", (int) randC);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          features.add(customerFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, customerKey, 3, featureMap, logic)) continue;
          // generate history 4, on a potentially remote warehouse
          long historyKey = randD + (randW2 * 100) + (randC * 10000);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          features.add(customerFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(1, noP, historyKey, 4, featureMap, logic)) continue;
          local++;
        }
      }
      // delivery txs
      else if (randomNum < 91) {
        System.out.println("Generated a delivery");
        // generate random warehouse 1
        long randW = (w == 1 ? 0 : random.nextInt(0, w));
        Pair<String, Integer> warehouseFeature =
            new Pair<String, Integer>("warehouseid", (int) randW);
        // iterate over all districts
        for (long i = 0; i < d; i++) {
          // generate random customer 3
          long randC = random.nextInt(0, c);
          long customerKey = i + (randW * 100) + (randC * 10000);
          Pair<String, Integer> customerFeature =
              new Pair<String, Integer>("customerid", (int) randC);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(customerFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(3, noP, customerKey, 3, featureMap, logic)) {
            stop = true;
            break;
          }
          // generate random order
          long order = random.nextInt(0, c);
          long orderKey = i + (randW * 100) + (order * 10000);
          Pair<String, Integer> orderFeature = new Pair<String, Integer>("orderid", (int) order);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(orderFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(3, noP, orderKey, 5, featureMap, logic)) {
            stop = true;
            break;
          }
          long newOrderKey = i + (randW * 100) + (order * 10000);
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(orderFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(3, noP, orderKey, 6, featureMap, logic)) {
            stop = true;
            break;
          }
          // generate number of items in order, between 5 and 15
          long randNoItems = random.nextInt(4, 15);
          // iterate over the the order items
          for (long j = 0; j < randNoItems; j++) {
            // generate order line key 7
            long orderLineKey = Long.valueOf(i + (randW * 100) + (order * 1000000) + (j * 10000));
            features = new ArrayList<>();
            features.add(warehouseFeature);
            features.add(orderFeature);
            featureMap = buildFeatureMap(features);
            if (!checkPart(3, noP, orderLineKey, 7, featureMap, logic)) {
              stop = true;
              break;
            }
          }
          if (stop) break;
        }
        if (!stop) local++;
      }
      // order status tx
      else if (randomNum < 95) {
        System.out.println("Generated an order status");
        // generate random warehouse 1
        long randW = (w == 1 ? 0 : random.nextInt(0, w));
        Pair<String, Integer> warehouseFeature =
            new Pair<String, Integer>("warehouseid", (int) randW);
        // generate random district 2
        long randD = random.nextInt(0, d);
        Pair<String, Integer> districtFeature =
            new Pair<String, Integer>("districtid", (int) randD);
        // generate random customer 3
        long randC = random.nextInt(0, c);
        Pair<String, Integer> customerFeature =
            new Pair<String, Integer>("customerid", (int) randC);
        long customerKey = randD + (randW * 100) + (randC * 10000);
        features = new ArrayList<>();
        features.add(warehouseFeature);
        features.add(districtFeature);
        features.add(customerFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(4, noP, customerKey, 3, featureMap, logic)) continue;
        // access order 6
        long orderKey = randD + (randW * 100) + (randC * 10000);
        features = new ArrayList<>();
        features.add(warehouseFeature);
        features.add(districtFeature);
        features.add(customerFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(4, noP, orderKey, 5, featureMap, logic)) continue;
        // generate number of items in order, between 5 and 15
        long randNoItems = random.nextInt(4, 15);
        for (int i = 0; i < randNoItems; i++) {
          // generate order line key 7
          long orderLineKey = Long.valueOf(randD + (randW * 100) + (randC * 1000000) + (i * 10000));
          features = new ArrayList<>();
          features.add(warehouseFeature);
          features.add(districtFeature);
          features.add(customerFeature);
          featureMap = buildFeatureMap(features);
          if (!checkPart(4, noP, orderLineKey, 7, featureMap, logic)) {
            stop = true;
            break;
          }
        }
        if (!stop) local++;
      }
      // stock level tx
      else {
        System.out.println("Generated a stock level");
        // generate random warehouse 1
        long randW = (w == 1 ? 0 : random.nextInt(0, w));
        Pair<String, Integer> warehouseFeature =
            new Pair<String, Integer>("warehouseid", (int) randW);
        // generate random district 2
        long randD = random.nextInt(0, d);
        Pair<String, Integer> districtFeature =
            new Pair<String, Integer>("districtid", (int) randD);
        long districtKey = randD + (randW * 100);
        features = new ArrayList<>();
        features.add(warehouseFeature);
        features.add(districtFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(5, noP, districtKey, 2, featureMap, logic)) continue;
        for (long i = 0; i < 20; i++) {
          // generate random order
          long randO = random.nextInt(0, c);
          Pair<String, Integer> orderFeature = new Pair<String, Integer>("orderid", (int) randO);
          long randNoItems = random.nextInt(5, 15);
          for (long j = 0; j < randNoItems; j++) {
            // generate order line key 7
            long orderLineKey =
                Long.valueOf(randD + (randW * 100) + (randO * 1000000) + (j * 10000));
            features = new ArrayList<>();
            features.add(warehouseFeature);
            features.add(districtFeature);
            features.add(orderFeature);
            featureMap = buildFeatureMap(features);
            if (!checkPart(5, noP, orderLineKey, 7, featureMap, logic)) {
              stop = true;
              break;
            }
            // generate a random item 8
            long randItem = random.nextInt(0, id);
            Pair<String, Integer> itemFeature = new Pair<String, Integer>("oliid", (int) randItem);
            // generate a order line warehouse key 9
            long orderLineWKey = (randW * 100000) + randItem;
            features = new ArrayList<>();
            features.add(warehouseFeature);
            features.add(itemFeature);
            featureMap = buildFeatureMap(features);
            if (!checkPart(5, noP, orderLineWKey, 9, featureMap, logic)) {
              stop = true;
              break;
            }
          }
          if (stop) break;
        }
        if (!stop) local++;
      }
    }
    // Print out the results
    System.out.println("Number of transactions in experiment: " + noTxs);
    System.out.println("Remote transactions: " + remote);
    System.out.println("Local transactions: " + local);
    double percent = ((double) remote / (double) noTxs);
    System.out.println("Percentage of remote transactions: " + (percent * 100) + "%");
  }

  public boolean checkPart(
      int txProfile,
      int noP,
      long key,
      int table,
      HashMap<String, Integer> features,
      LinkedHashMap<Integer, LinkedHashMap<Split, Integer>> logic) {
    // part the access belongs to
    int part = -1;
    // query the map to get the rules for correct txProfile
    LinkedHashMap<Split, Integer> rules = logic.get(txProfile);

    System.out.println("Table: " + table + " Key: " + key);

    // 1W2P
    if (w == 1 && noP == 2) {

      // extra situation for delivery in 1w workload, delivery always remote
      if (txProfile == 3 && w == 1) {
        System.out.println("Remote");
        remote++;
        return false;
      }

      if (table == 1 || table == 2 || table == 3 || table == 4) part = 1;
      else if (table == 9) part = 2;
      // Tables 5,6,7,8 left to deal with
      else if (table == 5 || table == 6 || table == 7) {
        int district_id = features.get("districtid");

        if (district_id <= 4) part = 2;
        else part = 1;
      }
    }

    // 2W2P
    else if (w == 2 && noP == 2) {
      if (table != 8) {
        int warehouse_id = features.get("warehouseid");

        if (warehouse_id <= 0) part = 1;
        else part = 2;
      }
    } else if (w == 1 && noP == 5) {

      // extra situation for delivery in 1w workload, delivery always remote
      if (txProfile == 3 && w == 1) {
        System.out.println("Remote");
        remote++;
        return false;
      }

      if (table == 1) {
        part = 1;
      } else if (table == 2 || table == 3 || table == 4) {
        int district_id = features.get("districtid");

        if (district_id <= 1) part = 5;
        else if (district_id <= 3 || district_id > 7) part = 1;
        else if (district_id <= 5) part = 3;
        else if (district_id <= 7) part = 2;
      } else if (table == 5 || table == 6 || table == 7) {
        int district_id = features.get("districtid");

        if (district_id <= 1) part = 4;
        else if (district_id <= 3) part = 1;
        else if (district_id <= 5) part = 3;
        else if (district_id <= 7) part = 2;
        else if (district_id <= 9) part = 5;
      } else if (table == 9) {
        if (key <= 50000) part = 4;
        else part = 5;
      }
    }

    System.out.println("Part: " + part);

    // check if local or remote
    if (currentPart == -1) {
      currentPart = part;
      return true;
    } else if (currentPart == part) {
      return true;
    } else {
      if (VertexPhi.checkTableReplicated(table)) {
        return true;
      }
      System.out.println("Remote");
      remote++;
      return false;
    }
  }

  // method that builds map of features for each access
  public HashMap<String, Integer> buildFeatureMap(ArrayList<Pair<String, Integer>> features) {
    // build a feature map
    HashMap<String, Integer> featureMap = new HashMap<>();
    // iterate over pairs of features and insert in map
    for (Pair<String, Integer> feature : features) {
      featureMap.put(feature.getKey(), feature.getValue());
    }
    return featureMap;
  }
}
