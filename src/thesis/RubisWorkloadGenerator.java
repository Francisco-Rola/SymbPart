package thesis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;

public class RubisWorkloadGenerator {
  private final WorkloadRandom random = new WorkloadRandom();

  // scaling factors
  private static final int users = WorkloadSchema.rubisUsers;
  private static final int items = WorkloadSchema.rubisItems;
  private static final int buy = WorkloadSchema.rubisBuy;
  private static final int bid = WorkloadSchema.rubisBid;
  private static final int comment = WorkloadSchema.rubisComment;
  private static final int region = WorkloadSchema.rubisRegion;
  private static final int category = WorkloadSchema.rubisCategory;

  // current partition for tx
  private long currentPart = -1;

  // no LOCAL transactions (single part)
  private int local = 0;
  // no REMOTE transactions (multi part)
  private int remote = 0;
  // num parts
  private int parts;

  // workload generator for Schism
  String nextTransaction() {
    StringBuilder traceLine = new StringBuilder();

    int randomNum = random.nextInt(0, 100);

    if (randomNum < 20) {

      long randItem = random.nextInt(0, items * category);
      traceLine.append("i" + randItem);

      long randBuy = random.nextInt(0, buy);
      traceLine.append(" i" + randItem + "y" + randBuy);

    } else if (randomNum < 40) {

      long randItem = random.nextInt(0, items * category);
      traceLine.append("i" + randItem);

      long randBid = random.nextInt(0, bid);
      traceLine.append(" i" + randItem + "d" + randBid);

    } else if (randomNum < 60) {

      long randFrom = random.nextInt(0, users * region);
      traceLine.append("u" + randFrom);
      long randTo = random.nextInt(0, users * region);
      traceLine.append(" u" + randTo);
      long randComment = random.nextInt(0, comment);
      traceLine.append(" u" + randFrom + "t" + randComment);

    } else if (randomNum < 80) {

      long randRegion = random.nextInt(0, region);
      traceLine.append("r" + randRegion);

      long randUser = random.nextInt(0, users * region);
      traceLine.append(" r" + randRegion + "u" + randUser);

    } else {

      long randCategory = random.nextInt(0, category);
      traceLine.append("c" + randCategory);

      long randItem = random.nextInt(0, items * category);
      traceLine.append(" c" + randCategory + "i" + randItem);
    }

    return traceLine.toString();
  }

  public void evaluateCatalystRubis(
      int noTxs, int noP, LinkedHashMap<Integer, LinkedHashMap<Split, Integer>> logic) {
    this.parts = noP;
    local = remote = 0;
    currentPart = -1;
    // printout test parameters
    System.out.println("NO users: " + users * region);
    System.out.println("NO items: " + items * category);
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
      // roll the dice to know which tx to generate
      int randomNum = random.nextInt(0, 100);
      // store buy txs
      if (randomNum < 0) {
        System.out.println("Generated a store buy");
        // generate a random item
        long randItem = random.nextInt(0, (category * 100000) + items);
        long itemKey = randItem;
        Pair<String, Integer> itemFeature = new Pair<String, Integer>("itemId", (int) randItem);
        features = new ArrayList<>();
        features.add(itemFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(3, itemKey, 2, featureMap, logic)) continue;
        // generate bought items
        long randBuy = random.nextInt(0, buy);
        long buyKey = randItem * 100 + randBuy;
        Pair<String, Integer> buyFeature = new Pair<String, Integer>("buyId", (int) randBuy);
        features = new ArrayList<>();
        features.add(itemFeature);
        features.add(buyFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(3, buyKey, 6, featureMap, logic)) continue;
        local++;
      }
      // store bid txs
      else if (randomNum < 0) {
        System.out.println("Generated a store bid");
        // generate a random item
        long randItem = random.nextInt(0, (category * 100000) + items);
        long itemKey = randItem;
        Pair<String, Integer> itemFeature = new Pair<String, Integer>("itemId", (int) randItem);
        features = new ArrayList<>();
        features.add(itemFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(4, itemKey, 2, featureMap, logic)) continue;
        // generate bid items
        long randBid = random.nextInt(0, bid);
        long bidKey = randItem * 1000 + randBid;
        Pair<String, Integer> bidFeature = new Pair<String, Integer>("bidId", (int) randBid);
        features = new ArrayList<>();
        features.add(itemFeature);
        features.add(bidFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(4, bidKey, 5, featureMap, logic)) continue;
        local++;
      }
      // store comment tx
      else if (randomNum < 100) {
        System.out.println("Generated a store comment");
        // generate a random from user
        long randFrom = random.nextInt(0, (region * 100000) + users);
        long fromKey = randFrom;
        Pair<String, Integer> fromFeature = new Pair<String, Integer>("fromId", (int) randFrom);
        features = new ArrayList<>();
        features.add(fromFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(5, fromKey, 1, featureMap, logic)) continue;
        // generate a random to user
        long randTo = random.nextInt(0, (region * 100000) + users);
        long toKey = randTo;
        Pair<String, Integer> toFeature = new Pair<String, Integer>("toId", (int) randTo);
        features = new ArrayList<>();
        features.add(toFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(5, toKey, 1, featureMap, logic)) continue;
        // generate a random comment
        long randComment = random.nextInt(0, comment);
        long commentKey = randFrom * 100 + randComment;
        Pair<String, Integer> commentFeature =
            new Pair<String, Integer>("commentId", (int) randComment);
        features = new ArrayList<>();
        features.add(fromFeature);
        features.add(commentFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(5, commentKey, 7, featureMap, logic)) continue;
        local++;
      }
      // register user tx
      else if (randomNum < 80) {
        System.out.println("Generated a register user");
        // generate a random region
        long randRegion = random.nextInt(0, region);
        long regionKey = randRegion;
        Pair<String, Integer> regionFeature =
            new Pair<String, Integer>("regionId", (int) randRegion);
        features = new ArrayList<>();
        features.add(regionFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(1, regionKey, 4, featureMap, logic)) continue;
        // generate a random user
        long randUser = random.nextInt(0, users);
        long userKey = (randRegion * 100000) + randUser;
        Pair<String, Integer> userFeature = new Pair<String, Integer>("userId", (int) randUser);
        features = new ArrayList<>();
        features.add(regionFeature);
        features.add(userFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(1, userKey, 1, featureMap, logic)) continue;
        local++;
      }
      // register item tx
      else {
        System.out.println("Generated a register item");
        // generate a random category
        long randCategory = random.nextInt(0, category);
        long categoryKey = randCategory;
        Pair<String, Integer> categoryFeature =
            new Pair<String, Integer>("categoryId", (int) randCategory);
        features = new ArrayList<>();
        features.add(categoryFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(2, categoryKey, 3, featureMap, logic)) continue;
        // generate a random item
        long randItem = random.nextInt(0, items);
        long itemKey = randItem + (randCategory * 100000);
        Pair<String, Integer> itemFeature = new Pair<String, Integer>("itemId", (int) randItem);
        features = new ArrayList<>();
        features.add(categoryFeature);
        features.add(itemFeature);
        featureMap = buildFeatureMap(features);
        if (!checkPart(2, itemKey, 2, featureMap, logic)) continue;
        local++;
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
      long key,
      int table,
      HashMap<String, Integer> features,
      LinkedHashMap<Integer, LinkedHashMap<Split, Integer>> logic) {
    // part the access belongs to
    int part = -1;

    System.out.println("Table: " + table + " Key: " + key);

    if (table == 1) {
      if (key <= 2999999) part = 1;
      else part = 2;
    } else if (table == 2) {
      if (key <= 499999) part = 1;
      else part = 2;
    } else if (table == 3) {
      int category_id = features.get("categoryId");

      if (category_id <= 4) part = 1;
      else part = 2;
    } else if (table == 4) {
      int region_id = features.get("regionId");

      if (region_id <= 29) part = 1;
      else part = 2;
    } else {
      if (features.containsKey("itemId")) {
        int item_id = features.get("itemId");

        if (item_id <= 2999999) part = 1;
        else part = 2;
      } else {
        int item_id = features.get("fromId");

        if (item_id <= 2999999) part = 1;
        else part = 2;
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
