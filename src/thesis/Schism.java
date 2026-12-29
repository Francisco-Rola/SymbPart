package thesis;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import weka.classifiers.trees.J48;
import weka.core.*;

final class Schism {
  static void tpcc(int maxWarehouse, int parts) {
    TPCCWorkloadGenerator generator = new TPCCWorkloadGenerator(maxWarehouse);
    run("tpcc", "wdc", parts, generator::nextTransaction);
  }

  static void rubis(int parts) {
    RubisWorkloadGenerator generator = new RubisWorkloadGenerator();
    run("rubis", "iucrydt", parts, generator::nextTransaction);
  }

  private static void run(
      String workload, String attributes, int parts, Supplier<String> generator) {
    Path directory = Settings.output().resolve("schism").resolve(workload);
    int training = Settings.positive("trainingTransactions", 1000);
    int evaluation = Settings.positive("evaluationTransactions", 10000);
    TraceGraph graph = new TraceGraph();
    try {
      Files.createDirectories(directory);
      try (BufferedWriter trace = Files.newBufferedWriter(directory.resolve("train.txt"))) {
        for (int i = 0; i < training; i++) {
          String transaction = generator.get();
          trace.write(transaction);
          trace.newLine();
          graph.add(transaction);
        }
      }
      Path input = directory.resolve("graph.txt");
      graph.write(input);
      List<String> assignments = MetisRunner.partition(input, parts, graph.keys.size(), false);
      Path file = directory.resolve("train.arff");
      try (BufferedWriter arff = Files.newBufferedWriter(file)) {
        arff.write("@relation parts\n");
        for (char feature : attributes.toCharArray())
          arff.write("@attribute " + feature + " numeric\n");
        StringJoiner classes = new StringJoiner(",", "{", "}");
        for (int i = 0; i < parts; i++) classes.add(String.valueOf(i));
        arff.write("@attribute class " + classes + "\n@data\n");
        int row = 0;
        for (String key : graph.keys.keySet()) {
          for (char feature : attributes.toCharArray()) arff.write(field(key, feature) + ",");
          arff.write(assignments.get(row++).trim());
          arff.newLine();
        }
      }
      Instances dataset;
      try (BufferedReader reader = Files.newBufferedReader(file)) {
        dataset = new Instances(reader);
      }
      dataset.setClassIndex(attributes.length());
      J48 model = new J48();
      model.buildClassifier(dataset);
      int distributed = 0;
      for (int i = 0; i < evaluation; i++) {
        if (crossesPartitions(generator.get(), attributes, model, dataset)) distributed++;
      }
      System.out.println("Schism distributed transactions: " + distributed + "/" + evaluation);
    } catch (Exception failure) {
      throw new IllegalStateException("Schism failed for " + workload, failure);
    }
  }

  static boolean crossesPartitions(String transaction, String attributes, J48 model, Instances data)
      throws Exception {
    int first = -1;
    for (String key : transaction.split(" ")) {
      Instance instance = new DenseInstance(data.numAttributes());
      instance.setDataset(data);
      for (int i = 0; i < attributes.length(); i++) {
        String value = field(key, attributes.charAt(i));
        if (!value.equals("?")) instance.setValue(i, Double.parseDouble(value));
      }
      double prediction = model.classifyInstance(instance);
      if (!Double.isFinite(prediction)) throw new IllegalStateException("No prediction for " + key);
      int part = (int) prediction;
      if (first >= 0 && part != first) return true;
      first = part;
    }
    return false;
  }

  static String field(String key, char feature) {
    int value = KeyField.read(key, feature);
    return value < 0 ? "?" : Integer.toString(value);
  }
}
