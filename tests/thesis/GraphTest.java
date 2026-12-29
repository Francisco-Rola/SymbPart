package thesis;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class GraphTest {
    @Test public void earlierOwnersReceiveEachSharedKeyOnce() {
        NewSplitter splitter = new NewSplitter();
        for (int run = 0; run < 2; run++) {
            LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph = GraphDemo.build(splitter);
            List<GraphVertex> vertices = new ArrayList<>(graph.keySet());
            assertEquals(3, vertices.size());
            assertEquals(1, vertices.get(0).getVertexID());
            assertEquals(5, vertices.get(0).getVertexWeight());
            assertEquals(3, vertices.get(1).getVertexWeight());
            assertEquals(2, vertices.get(2).getVertexWeight());
            assertEquals(2, graph.get(vertices.get(1)).get(0).getEdgeWeight());
            List<GraphEdge> edges = graph.get(vertices.get(2));
            assertEquals(2, edges.size());
            assertEquals(1, edges.get(0).getDest());
            assertEquals(1, edges.get(0).getEdgeWeight());
            assertEquals(2, edges.get(1).getDest());
            assertEquals(3, edges.get(1).getEdgeWeight());
        }
    }

    @Test public void validatesAssignmentsBeforePublishingRules() {
        Partitioner p = new Partitioner(GraphDemo.build(new NewSplitter()), 2);
        p.readAssignments(Arrays.asList("1", "0", "1"));
        assertEquals(3, p.getPartLogic().size());
        assertTrue(p.getPartLogic().get(2).containsValue(0));
        assertThrows(IllegalArgumentException.class, () -> p.readAssignments(Arrays.asList("0", "1")));
        assertThrows(IllegalArgumentException.class, () -> p.readAssignments(Arrays.asList("0", "0", "2")));
        assertTrue(p.getPartLogic().get(1).containsValue(1));
    }

    @Test public void duplicateKeysWithinOneProfileDoNotCreateSelfEdges() {
        VertexSigma sigma = new VertexSigma(new java.util.HashSet<String>());
        for (String expr : Arrays.asList("customerid", "customerid + 1")) {
            Pair<VertexRho, VertexPhi> access = CountingTest.access(expr, 0, 3);
            sigma.getRhos().put(access.getKey(), access.getValue());
        }
        LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> input = new LinkedHashMap<>();
        input.put(new GraphVertex(sigma, 1), new ArrayList<>());
        NewSplitter splitter = new NewSplitter();
        splitter.inputSplitFactor = 1;
        splitter.printFinalBreakdown = false;
        splitter.metisFile = new java.io.File("target/symbpart/test.txt");
        LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> result = splitter.splitGraph(input);
        GraphVertex only = result.keySet().iterator().next();
        assertEquals(5, only.getVertexWeight());
        assertTrue(result.get(only).isEmpty());
        for (VertexRho key : only.getSigma().getRhos().keySet()) {
            assertTrue(only.getSigma().getRhos().containsKey(key));
        }
    }

    @Test public void rejectUnknownWorkloads() {
        assertThrows(IllegalArgumentException.class, () -> Artifact.main(new String[]{"1", "1", "9"}));
        assertThrows(IllegalArgumentException.class, () -> Artifact.main(new String[]{"plan", "tpcc", "1", "1"}));
    }
}
