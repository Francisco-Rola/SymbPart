package thesis;

import org.roaringbitmap.RoaringBitmap;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public class NewSplitter {
    boolean replication = true;
    public int tableSplitFactor = 2;
    public int inputSplitFactor = GraphBuilder.noP;
    int noEdges = 0;
    int noVertices = 0;

    private LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> splitGraph = new LinkedHashMap<>();
    private LinkedHashMap<Integer, ArrayList<String>> splits = new LinkedHashMap<>();
    private HashSet<String> previousSplits = new HashSet<>();

    private final RoaringBitmapResidualSupport roaringResiduals = new RoaringBitmapResidualSupport(
            new RoaringBitmapResidualSupport.Backend() {
                public boolean isTableReplicated(int tableNo) { return VertexPhi.checkTableReplicated(tableNo); }
                public void addEdge(GraphVertex vertex, GraphEdge edge,
                                    LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph) {
                    NewSplitter.this.addEdge(vertex, edge, graph);
                }
            }, replication);

    public long bitmapEnumerationLimit = 50_000_000L;
    public RoaringBitmapResidualSupport.NonEnumerablePolicy nonEnumerablePolicy =
            RoaringBitmapResidualSupport.NonEnumerablePolicy.FAIL_FAST;

    public boolean verboseBenchmark = false;
    public boolean liveProfiling = false;
    public boolean printFinalBreakdown = true;
    public long liveProfilingIntervalMs = 5_000L;
    public long slowSolverCallMs = 10_000L;

    public boolean useSatPrecheckBeforeApproxMc = false;
    public String approxMcEpsilon = "0.8";
    public String approxMcDelta = "0.2";
    public String solverTmpDir = ".";
    public boolean projectApproxMcOnItem = true;
    public int residualCorrectionDepth = 0;
    public int maxBlockersPerQuery = 0;

    private long analyseBitmapComparisons = 0L;
    private long analyseBitmapOverlaps = 0L;
    private long analyseNonEnumerableFallbacks = 0L;
    private long analyseBitmapMs = 0L;

    private long groupRhosMs = 0L;
    private long analyseTablesMs = 0L;
    private long chooseSplitsMs = 0L;
    private long addVerticesEdgesMs = 0L;
    private long buildMetisMs = 0L;
    private long printMetisMs = 0L;

    public LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> splitGraph(
            LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph) {
        long totalStart = System.currentTimeMillis();
        resetForRun();
        int totalProfiles = graph.size();
        int txProfile = 1;
        for (GraphVertex v : graph.keySet()) {
            long t0 = System.currentTimeMillis();
            HashMap<VertexRho, VertexPhi> rhos = v.getSigma().getRhos();
            HashMap<Integer, ArrayList<Pair<VertexRho, VertexPhi>>> buckets = groupRhos(rhos);
            groupRhosMs += System.currentTimeMillis() - t0;

            t0 = System.currentTimeMillis();
            HashMap<Integer, ArrayList<HashSet<String>>> possibleSplits = analyseTables(buckets);
            analyseTablesMs += System.currentTimeMillis() - t0;

            t0 = System.currentTimeMillis();
            ArrayList<String> selectedSplits = getSplits(possibleSplits);
            printSplits(txProfile, selectedSplits);
            chooseSplitsMs += System.currentTimeMillis() - t0;

            t0 = System.currentTimeMillis();
            applySplit(v.getSigma(), selectedSplits, txProfile);
            addVerticesEdgesMs += System.currentTimeMillis() - t0;

            if (verboseBenchmark || liveProfiling) printProgress(txProfile, totalProfiles);
            txProfile++;
        }
        long t0 = System.currentTimeMillis();
        LinkedHashMap<Integer, Pair<Integer, HashMap<Integer, Integer>>> metisGraph = buildMETISGraph();
        buildMetisMs += System.currentTimeMillis() - t0;
        t0 = System.currentTimeMillis();
        printMETISfile(metisGraph);
        printMetisMs += System.currentTimeMillis() - t0;
        if (printFinalBreakdown || verboseBenchmark || liveProfiling) {
            printBenchmarkSummary(System.currentTimeMillis() - totalStart, totalProfiles);
        }
        return splitGraph;
    }

    private void resetForRun() {
        splitGraph = new LinkedHashMap<>();
        splits = new LinkedHashMap<>();
        previousSplits = new HashSet<>();
        noEdges = 0;
        noVertices = 0;
        groupRhosMs = analyseTablesMs = chooseSplitsMs = addVerticesEdgesMs = buildMetisMs = printMetisMs = 0L;
        analyseBitmapComparisons = analyseBitmapOverlaps = analyseNonEnumerableFallbacks = analyseBitmapMs = 0L;
        roaringResiduals.enumerationLimit = bitmapEnumerationLimit;
        roaringResiduals.nonEnumerablePolicy = nonEnumerablePolicy;
        roaringResiduals.reset();
    }

    private void printProgress(int profile, int totalProfiles) {
        int width = 30;
        int filled = totalProfiles == 0 ? width : (int) ((long) profile * width / totalProfiles);
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < width; i++) bar.append(i < filled ? '=' : ' ');
        System.out.println("Profiles [" + bar + "] " + profile + "/" + totalProfiles + " splitVertices=" + splitGraph.size());
    }

    private void printBenchmarkSummary(long totalMs, int totalProfiles) {
        long accountedMs = groupRhosMs + analyseTablesMs + chooseSplitsMs
                + addVerticesEdgesMs + buildMetisMs + printMetisMs;
        long otherMs = Math.max(0L, totalMs - accountedMs);

        System.out.println();
        System.out.println("============================================================");
        System.out.println(" NewSplitter execution breakdown");
        System.out.println("============================================================");
        System.out.println("Profiles processed      : " + totalProfiles);
        System.out.println("Requested partitions    : " + inputSplitFactor);
        System.out.println("Generated split vertices: " + splitGraph.size());
        System.out.println("METIS vertices          : " + noVertices);
        System.out.println("METIS undirected edges  : " + (noEdges / 2));
        System.out.println();
        System.out.println(String.format("%-26s %12s %9s", "Component", "Time", "Percent"));
        System.out.println("------------------------------------------------------------");
        printTimingLine("Group rhos", groupRhosMs, totalMs);
        printTimingLine("Analyse tables", analyseTablesMs, totalMs);
        printTimingLine("Choose/expand splits", chooseSplitsMs, totalMs);
        printTimingLine("Add vertices + edges", addVerticesEdgesMs, totalMs);
        printTimingLine("Build METIS graph", buildMetisMs, totalMs);
        printTimingLine("Write METIS file", printMetisMs, totalMs);
        if (otherMs > 0) printTimingLine("Other", otherMs, totalMs);
        System.out.println("------------------------------------------------------------");
        printTimingLine("Total", totalMs, totalMs);
        System.out.println();

        System.out.println("Roaring bitmap work");
        System.out.println("------------------------------------------------------------");
        System.out.println("Analyse comparisons     : " + analyseBitmapComparisons);
        System.out.println("Analyse overlaps        : " + analyseBitmapOverlaps);
        System.out.println("Analyse fallbacks       : " + analyseNonEnumerableFallbacks);
        System.out.println("Analyse bitmap time     : " + formatMs(analyseBitmapMs));
        System.out.println("Residual/edge stats     : " + roaringResiduals.liveStats());
        System.out.println("============================================================");
        System.out.println();
    }

    private void printTimingLine(String label, long ms, long totalMs) {
        double pct = totalMs <= 0L ? 0.0 : (100.0 * (double) ms / (double) totalMs);
        System.out.println(String.format("%-26s %12s %8.2f%%", label, formatMs(ms), pct));
    }

    private String formatMs(long ms) {
        if (ms < 1_000L) return ms + " ms";
        return String.format("%.3f s", ms / 1000.0);
    }

    private HashMap<Integer, ArrayList<Pair<VertexRho, VertexPhi>>> groupRhos(HashMap<VertexRho, VertexPhi> rhos) {
        HashMap<Integer, ArrayList<Pair<VertexRho, VertexPhi>>> buckets = new HashMap<>();
        for (Map.Entry<VertexRho, VertexPhi> entry : rhos.entrySet()) {
            VertexRho rho = entry.getKey();
            int tableNo = Integer.parseInt(rho.getTable());
            if (tableNo > 9) continue;
            buckets.computeIfAbsent(tableNo, ignored -> new ArrayList<>())
                    .add(new Pair<VertexRho, VertexPhi>(rho, entry.getValue()));
        }
        return buckets;
    }

    private HashMap<Integer, ArrayList<HashSet<String>>> analyseTables(
            HashMap<Integer, ArrayList<Pair<VertexRho, VertexPhi>>> buckets) {
        HashMap<Integer, ArrayList<HashSet<String>>> possibleSplits = new HashMap<>();
        for (Map.Entry<Integer, ArrayList<Pair<VertexRho, VertexPhi>>> entry : buckets.entrySet()) {
            int table = entry.getKey();
            ArrayList<Pair<VertexRho, VertexPhi>> tableRhos = entry.getValue();
            ArrayList<HashSet<String>> tableSplits = new ArrayList<>();
            if (tableRhos.size() == 1) {
                HashSet<String> vars = verifiedVars(tableRhos.get(0));
                if (!vars.isEmpty()) { tableSplits.add(vars); possibleSplits.put(table, tableSplits); }
                else putTableSplitIfNeeded(possibleSplits, table);
                continue;
            }
            boolean sawOverlap = false;
            boolean usedNonEnumerableFallback = false;
            LinkedHashSet<String> uniqueSplitSets = new LinkedHashSet<>();
            outer:
            for (int i = 0; i < tableRhos.size(); i++) {
                Pair<VertexRho, VertexPhi> a = tableRhos.get(i);
                for (int j = i + 1; j < tableRhos.size(); j++) {
                    Pair<VertexRho, VertexPhi> b = tableRhos.get(j);
                    Boolean intersects = roaringIntersectsForAnalyse(a, b);
                    if (intersects == null) { usedNonEnumerableFallback = true; break outer; }
                    if (intersects) { sawOverlap = true; break outer; }
                    HashSet<String> vars = verifiedVars(a);
                    vars.addAll(verifiedVars(b));
                    if (!vars.isEmpty()) addUniqueSplitSet(tableSplits, uniqueSplitSets, vars);
                }
            }
            if (usedNonEnumerableFallback) {
                analyseNonEnumerableFallbacks++;
                HashSet<String> heuristic = heuristicSplitVars(tableRhos);
                if (!heuristic.isEmpty()) { tableSplits.clear(); tableSplits.add(heuristic); possibleSplits.put(table, tableSplits); }
                else putTableSplitIfNeeded(possibleSplits, table);
            } else if (sawOverlap) {
                HashSet<String> common = commonSplitVars(tableRhos);
                if (!common.isEmpty()) { tableSplits.clear(); tableSplits.add(common); possibleSplits.put(table, tableSplits); }
                else putTableSplitIfNeeded(possibleSplits, table);
            } else if (!tableSplits.isEmpty()) possibleSplits.put(table, tableSplits);
            else putTableSplitIfNeeded(possibleSplits, table);
        }
        return possibleSplits;
    }

    private Boolean roaringIntersectsForAnalyse(Pair<VertexRho, VertexPhi> a, Pair<VertexRho, VertexPhi> b) {
        long t0 = System.currentTimeMillis();
        analyseBitmapComparisons++;
        try {
            RoaringBitmap ba = roaringResiduals.materializeForAnalysis(a.getKey(), a.getValue());
            RoaringBitmap bb = roaringResiduals.materializeForAnalysis(b.getKey(), b.getValue());
            boolean intersects = !RoaringBitmap.and(ba, bb).isEmpty();
            if (intersects) analyseBitmapOverlaps++;
            return intersects;
        } catch (RoaringBitmapResidualSupport.NonEnumerableRhoException e) {
            return null;
        } finally {
            analyseBitmapMs += System.currentTimeMillis() - t0;
        }
    }

    private HashSet<String> verifiedVars(Pair<VertexRho, VertexPhi> rhoPhi) {
        HashSet<String> vars = new HashSet<>();
        for (String var : rhoPhi.getKey().getVariables()) {
            if (var.startsWith("ir")) continue;
            Pair<Integer, Integer> range = rhoPhi.getValue().getPhi().get(var);
            if (range != null && range.getValue() - range.getKey() > 0) vars.add(var);
        }
        return vars;
    }

    private HashSet<String> commonSplitVars(ArrayList<Pair<VertexRho, VertexPhi>> rhos) {
        HashSet<String> common = new HashSet<>();
        boolean first = true;
        for (Pair<VertexRho, VertexPhi> rhoPhi : rhos) {
            if (rhoPhi.getKey().getProb() < 0.5) continue;
            HashSet<String> vars = verifiedVars(rhoPhi);
            if (first) { common.addAll(vars); first = false; } else common.retainAll(vars);
            if (common.isEmpty()) break;
        }
        return common;
    }

    private HashSet<String> heuristicSplitVars(ArrayList<Pair<VertexRho, VertexPhi>> rhos) {
        HashMap<String, Integer> freq = new HashMap<>();
        HashMap<String, Integer> maxRange = new HashMap<>();
        for (Pair<VertexRho, VertexPhi> rhoPhi : rhos) {
            for (String var : rhoPhi.getKey().getVariables()) {
                if (var.startsWith("ir")) continue;
                Pair<Integer, Integer> range = rhoPhi.getValue().getPhi().get(var);
                if (range == null) continue;
                int size = range.getValue() - range.getKey() + 1;
                if (size <= 1) continue;
                freq.put(var, freq.getOrDefault(var, 0) + 1);
                maxRange.put(var, Math.max(maxRange.getOrDefault(var, 0), size));
            }
        }
        String best = null; long bestScore = Long.MIN_VALUE;
        for (String var : freq.keySet()) {
            long score = 1000L * freq.get(var) + maxRange.get(var);
            if (previousSplits.contains(var)) score += 1_000_000L;
            if (score > bestScore) { bestScore = score; best = var; }
        }
        HashSet<String> result = new HashSet<>();
        if (best != null) result.add(best);
        return result;
    }

    private void addUniqueSplitSet(ArrayList<HashSet<String>> splits, LinkedHashSet<String> seen, HashSet<String> vars) {
        ArrayList<String> sorted = new ArrayList<>(vars);
        java.util.Collections.sort(sorted);
        String key = sorted.toString();
        if (seen.add(key)) splits.add(vars);
    }

    private void putTableSplitIfNeeded(HashMap<Integer, ArrayList<HashSet<String>>> possibleSplits, int table) {
        if (replication && VertexPhi.checkTableReplicated(table)) { possibleSplits.remove(table); return; }
        if (VertexPhi.getTableRange(table) > 0) possibleSplits.put(table, null);
    }

    private ArrayList<String> getSplits(HashMap<Integer, ArrayList<HashSet<String>>> possibleSplits) {
        ArrayList<String> result = new ArrayList<>();
        ArrayList<HashSet<String>> requirements = new ArrayList<>();
        for (Map.Entry<Integer, ArrayList<HashSet<String>>> entry : possibleSplits.entrySet()) {
            if (entry.getValue() == null) { if (VertexPhi.getTableRange(entry.getKey()) != 0) result.add("#" + entry.getKey()); }
            else requirements.addAll(entry.getValue());
        }
        while (!requirements.isEmpty()) {
            String best = chooseBestSplitVar(requirements);
            if (best == null) break;
            result.add(best); previousSplits.add(best);
            ArrayList<HashSet<String>> remaining = new ArrayList<>();
            for (HashSet<String> req : requirements) if (!req.contains(best)) remaining.add(req);
            requirements = remaining;
        }
        for (String split : result) previousSplits.add(split);
        return result;
    }

    private String chooseBestSplitVar(ArrayList<HashSet<String>> requirements) {
        HashMap<String, Integer> coverage = new HashMap<>();
        for (HashSet<String> req : requirements) for (String var : req) coverage.put(var, coverage.getOrDefault(var, 0) + 1);
        String best = null; long bestScore = Long.MIN_VALUE;
        for (Map.Entry<String, Integer> entry : coverage.entrySet()) {
            long score = entry.getValue();
            if (previousSplits.contains(entry.getKey())) score += 1_000_000L;
            if (score > bestScore) { bestScore = score; best = entry.getKey(); }
        }
        return best;
    }

    private void printSplits(int counter, ArrayList<String> splitVars) { splits.put(counter, splitVars); }

    private Pair<Integer, Integer> getSplitRange(LinkedHashMap<VertexRho, VertexPhi> rhos, String splitVar) {
        for (Map.Entry<VertexRho, VertexPhi> entry : rhos.entrySet())
            if (entry.getKey().getVariables().contains(splitVar)) return entry.getValue().getPhi().get(splitVar);
        return null;
    }

    private void applySplit(VertexSigma sigma, ArrayList<String> selectedSplits, int txProfile) {
        ArrayList<VertexSigma> newSigmas = generateSigmas(sigma, selectedSplits, txProfile);
        for (VertexSigma newSigma : newSigmas) addVertexSMT(new GraphVertex(newSigma, txProfile, true), splitGraph);
    }

    private ArrayList<VertexSigma> generateSigmas(VertexSigma sigma, ArrayList<String> selectedSplits, int txProfile) {
        int noSplits = 1;
        LinkedHashMap<String, Integer> splitsPerParameter = new LinkedHashMap<>();
        for (String split : selectedSplits) {
            if (split.startsWith("#")) { noSplits *= tableSplitFactor; splitsPerParameter.put(split, tableSplitFactor); }
            else {
                Pair<Integer, Integer> inputRange = getSplitRange(sigma.getRhos(), split);
                if (inputRange == null) continue;
                int splitRange = inputRange.getValue() - inputRange.getKey() + 1;
                int splitFactor = Math.min(inputSplitFactor, splitRange);
                while (splitFactor > 1 && splitRange / splitFactor < 1) splitFactor--;
                noSplits *= splitFactor; splitsPerParameter.put(split, splitFactor);
            }
        }
        List<List<VertexSigma>> finalSigmas = new ArrayList<>();
        List<VertexSigma> newSigmas = new ArrayList<>();
        for (int i = 0; i < noSplits; i++) newSigmas.add(new VertexSigma(sigma));
        finalSigmas.add(newSigmas);
        for (Map.Entry<String, Integer> split : splitsPerParameter.entrySet()) {
            int noSplitsParameter = split.getValue();
            List<List<VertexSigma>> temp = new ArrayList<>();
            for (List<VertexSigma> partitions : finalSigmas) temp.addAll(partition(partitions, noSplitsParameter));
            for (int i = 0; i < temp.size(); i++) {
                for (int j = 0; j < temp.get(i).size(); j++) {
                    if (split.getKey().startsWith("#")) temp.get(i).set(j, tableSplit(temp.get(i).get(j), split.getKey(), noSplitsParameter, i % noSplitsParameter));
                    else temp.get(i).set(j, rhoInputSplit(temp.get(i).get(j), split.getKey(), getSplitRange(sigma.getRhos(), split.getKey()), noSplitsParameter, i % noSplitsParameter));
                }
            }
            finalSigmas.clear(); finalSigmas.addAll(temp);
        }
        ArrayList<VertexSigma> sigmas = new ArrayList<>();
        for (List<VertexSigma> entry : finalSigmas) sigmas.addAll(entry);
        return sigmas;
    }

    public List<List<VertexSigma>> partition(List<VertexSigma> originalList, int noParts) {
        if (noParts <= 0) throw new IllegalArgumentException("noParts must be positive");
        if (originalList.isEmpty()) return new ArrayList<>();
        int partitionSize = Math.max(1, originalList.size() / noParts);
        List<List<VertexSigma>> partitions = new ArrayList<>();
        for (int i = 0; i < originalList.size(); i += partitionSize) partitions.add(originalList.subList(i, Math.min(i + partitionSize, originalList.size())));
        return partitions;
    }

    private Pair<Integer, Integer> splitInclusiveRange(int low, int high, int parts, int section) {
        if (parts <= 0) throw new IllegalArgumentException("parts must be positive");
        if (section < 0 || section >= parts) throw new IllegalArgumentException("invalid section");
        if (high < low) throw new IllegalArgumentException("invalid range: " + low + ".." + high);
        int size = high - low + 1;
        int base = size / parts;
        int remainder = size % parts;
        int startOffset = section * base + Math.min(section, remainder);
        int sectionLength = base + (section < remainder ? 1 : 0);
        return new Pair<Integer, Integer>(low + startOffset, low + startOffset + sectionLength - 1);
    }

    private VertexSigma rhoInputSplit(VertexSigma sigma, String splitParam, Pair<Integer, Integer> inputRange, int noSplits, int section) {
        Pair<Integer, Integer> sectionRange = splitInclusiveRange(inputRange.getKey(), inputRange.getValue(), noSplits, section);
        for (Map.Entry<VertexRho, VertexPhi> rhoPhi : sigma.getRhos().entrySet()) {
            boolean tableAlreadySplit = false;
            String tableSplit = "#" + rhoPhi.getKey().getTable();
            for (Split s : sigma.getSplits()) if (s.getSplitParam().equals(tableSplit)) { tableAlreadySplit = true; break; }
            if (tableAlreadySplit) continue;
            if (rhoPhi.getKey().getVariables().contains(splitParam)) rhoPhi.getValue().getPhi().put(splitParam, sectionRange);
        }
        sigma.addSplit(new Split(splitParam, sectionRange.getKey(), sectionRange.getValue()));
        return sigma;
    }

    private VertexSigma tableSplit(VertexSigma sigma, String splitParam, int noSplits, int section) {
        String tableNo = splitParam.substring(1);
        int tableRange = VertexPhi.getTableRange(Integer.parseInt(tableNo));
        Pair<Integer, Integer> sectionRange = splitInclusiveRange(0, tableRange, noSplits, section);
        for (Map.Entry<VertexRho, VertexPhi> rhoPhi : sigma.getRhos().entrySet())
            if (rhoPhi.getKey().getTable().equals(tableNo)) rhoPhi.getKey().splitRho(sectionRange.getKey(), sectionRange.getValue() + 1);
        sigma.addSplit(new Split(splitParam, sectionRange.getKey(), sectionRange.getValue()));
        return sigma;
    }

    private void addVertexSMT(GraphVertex newVertex, LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph) { roaringResiduals.addVertex(newVertex, graph); }
    private void addEdge(GraphVertex v, GraphEdge edge, LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph) { graph.get(v).add(edge); }

    private LinkedHashMap<Integer, Pair<Integer, HashMap<Integer, Integer>>> buildMETISGraph() {
        LinkedHashMap<Integer, Pair<Integer, HashMap<Integer, Integer>>> METISGraph = new LinkedHashMap<>();
        for (Map.Entry<GraphVertex, ArrayList<GraphEdge>> vertex : splitGraph.entrySet()) {
            HashMap<Integer, Integer> edges = new HashMap<>();
            for (GraphEdge e : vertex.getValue()) {
                int edgeDst = e.getDest(); int edgeWeight = e.getEdgeWeight();
                if (edges.containsKey(edgeDst)) edges.put(edgeDst, edges.get(edgeDst) + edgeWeight);
                else { noEdges++; edges.put(edgeDst, edgeWeight); }
            }
            noVertices++;
            METISGraph.put(vertex.getKey().getVertexID(), new Pair<Integer, HashMap<Integer, Integer>>(vertex.getKey().getVertexWeight(), edges));
        }
        for (Map.Entry<Integer, Pair<Integer, HashMap<Integer, Integer>>> entry : METISGraph.entrySet()) {
            int edgeDest = entry.getKey();
            for (Map.Entry<Integer, Integer> edge : entry.getValue().getValue().entrySet()) {
                HashMap<Integer, Integer> graphEdges = METISGraph.get(edge.getKey()).getValue();
                if (graphEdges.containsKey(edgeDest)) graphEdges.put(edgeDest, graphEdges.get(edgeDest) + edge.getValue());
                else { noEdges++; graphEdges.put(edgeDest, edge.getValue()); }
            }
        }
        return METISGraph;
    }

    private void printMETISfile(LinkedHashMap<Integer, Pair<Integer, HashMap<Integer, Integer>>> graph) {
        File metis = new File("metis.txt");
        try { metis.createNewFile(); } catch (IOException e) { System.out.println("Error while creating METIS file!"); e.printStackTrace(); }
        try {
            FileWriter metisFile = new FileWriter("metis.txt");
            metisFile.append(noVertices + " " + noEdges / 2 + " " + "011\n");
            for (Map.Entry<Integer, Pair<Integer, HashMap<Integer, Integer>>> vertex : graph.entrySet()) {
                metisFile.append(String.valueOf(vertex.getValue().getKey()));
                for (Map.Entry<Integer, Integer> edge : vertex.getValue().getValue().entrySet()) metisFile.append(" " + edge.getKey() + " " + edge.getValue());
                metisFile.append("\n");
            }
            metisFile.close();
        } catch (IOException e) { System.out.println("Error on generating METIS file!"); e.printStackTrace(); }
    }

    public LinkedHashMap<Integer, ArrayList<String>> getSplits() { return splits; }
}