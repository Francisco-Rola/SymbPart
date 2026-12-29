package thesis;

import static org.junit.Assert.*;

import java.nio.file.*;
import java.util.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class RefactoringTest {
  @Rule public TemporaryFolder folder = new TemporaryFolder();

  @Test
  public void warehouseBoundsBelongToTheirPlan() {
    WorkloadSchema small = WorkloadSchema.tpcc(1);
    WorkloadSchema large = WorkloadSchema.tpcc(10);
    assertEquals(9, large.upperBound("olsupplywid12"));
    assertEquals(0, small.upperBound("warehouseid"));
    assertEquals(99999, small.tableRange(9));
    assertEquals(999999, large.tableRange(9));
    assertEquals(5999999, WorkloadSchema.rubis().upperBound("toId"));
    assertThrows(IllegalArgumentException.class, () -> small.upperBound("typo"));
    assertThrows(IllegalArgumentException.class, () -> WorkloadSchema.tpcc(0));
  }

  @Test
  public void parsingAnotherWorkloadDoesNotClearPreviousVertices() throws Exception {
    SEParser first = new SEParser(new String[] {"profiles/tpcc/payment_new.txt"});
    assertFalse(first.getVertices().isEmpty());
    assertTrue(new SEParser(new String[0]).getVertices().isEmpty());
    assertFalse(first.getVertices().isEmpty());
  }

  @Test
  public void rangesCoverEveryIdExactlyOnce() {
    for (int count = 1; count <= 20; count++) {
      for (int parts = 1; parts <= count; parts++) {
        int next = 7;
        for (int i = 0; i < parts; i++) {
          Pair<Integer, Integer> range = NewSplitter.splitInclusiveRange(7, 6 + count, parts, i);
          assertEquals(next, (int) range.getKey());
          assertTrue(range.getValue() >= next);
          next = range.getValue() + 1;
        }
        assertEquals(7 + count, next);
      }
    }
    assertThrows(IllegalArgumentException.class, () -> NewSplitter.splitInclusiveRange(1, 2, 3, 0));
  }

  @Test
  public void invalidOverridesFailBeforeExecution() {
    String key = "symbpart.testSetting";
    String prior = System.getProperty(key);
    try {
      System.setProperty(key, "NaN");
      assertThrows(IllegalArgumentException.class, () -> Settings.fraction("testSetting", 0.1));
      System.setProperty(key, "0");
      assertThrows(IllegalArgumentException.class, () -> Settings.positive("testSetting", 5));
    } finally {
      if (prior == null) System.clearProperty(key);
      else System.setProperty(key, prior);
    }
  }

  @Test
  public void deploymentUsesZeroBasedNodesAndArchivedBoundaries() {
    CustomKeyPartitioner first = new CustomKeyPartitioner(1, 3);
    CustomKeyPartitioner second = new CustomKeyPartitioner(2, 3);
    first.validateNode(0);
    assertThrows(IllegalArgumentException.class, () -> first.validateNode(5));
    assertEquals(4, first.getSegment("3,w1d9c50"));
    assertEquals(3, second.getSegment("3,w1d9c50"));
    assertEquals(4, second.getSegment("3,w1d10c50"));
    assertEquals(1, new CustomKeyPartitioner(1, 2).getSegment("1,w2"));
    assertEquals(0, new CustomKeyPartitioner(1, 1).getSegment("1,w2d5"));
  }

  @Test
  public void duplicateTraceKeysDoNotMultiplyCoaccess() throws Exception {
    TraceGraph graph = new TraceGraph();
    graph.add("w1 w1 w1d2");
    graph.add("w1d2 w1");
    Path file = folder.newFile().toPath();
    graph.write(file);
    assertEquals(Arrays.asList("2 1 001", "2 2", "1 2"), Files.readAllLines(file));
    assertEquals("12", Schism.field("w1d12c3", 'd'));
    assertEquals("?", Schism.field("w1d12", 'c'));
  }

  @Test
  public void oppositeContributionsProduceSymmetricWeights() throws Exception {
    LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph = new LinkedHashMap<>();
    VertexSigma sigma = new VertexSigma(new HashSet<>());
    GraphVertex a = new GraphVertex(sigma, 1, 1), b = new GraphVertex(sigma, 2, 2);
    graph.put(a, new ArrayList<>(Arrays.asList(new GraphEdge(1, 2, 3))));
    graph.put(b, new ArrayList<>(Arrays.asList(new GraphEdge(2, 1, 7))));
    Path file = folder.newFile().toPath();
    new MetisGraph(graph).write(file);
    List<String> rows = Files.readAllLines(file);
    assertEquals("2 1 011", rows.get(0));
    assertTrue(rows.get(1).endsWith(" 2 10"));
    assertTrue(rows.get(2).endsWith(" 1 10"));
  }

  @Test
  public void rejectsTruncatedProfileWithItsPath() throws Exception {
    Path file = folder.newFile().toPath();
    Files.write(file, Arrays.asList("[PC1]"));
    java.io.IOException failure =
        assertThrows(java.io.IOException.class, () -> new SEParser(new String[] {file.toString()}));
    assertTrue(failure.getMessage().contains(file.toString()));
  }

  @Test
  public void classifierDetectsCrossPartitionTransactions() throws Exception {
    String data =
        "@relation sample\n"
            + "@attribute i numeric\n"
            + "@attribute class {0,1}\n"
            + "@data\n"
            + "1,0\n"
            + "2,0\n"
            + "3,0\n"
            + "10,1\n"
            + "11,1\n"
            + "12,1\n";
    weka.core.Instances examples = new weka.core.Instances(new java.io.StringReader(data));
    examples.setClassIndex(1);
    weka.classifiers.trees.J48 tree = new weka.classifiers.trees.J48();
    tree.buildClassifier(examples);
    assertTrue(Schism.crossesPartitions("i1 i12", "i", tree, examples));
    assertFalse(Schism.crossesPartitions("i1 i2", "i", tree, examples));
  }
}
