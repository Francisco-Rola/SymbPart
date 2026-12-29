package thesis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.roaringbitmap.longlong.Roaring64NavigableMap;
import thesis.KeyExpression.Expr;

/**
 * Exact residual edge construction using Roaring64NavigableMap item sets.
 *
 * <p>Semantics implemented here are the asymmetric ownership semantics used by the splitter: -
 * vertices are inserted in graph order; - older vertices keep ownership of their local residual
 * items; - when a new rho overlaps an older residual owner, the overlap becomes a remote edge from
 * the new vertex to the old vertex; - the overlap is removed only from the new rho's residual set.
 *
 * <p>Counting is exact for enumerable rho/phi domains. This class intentionally does not call
 * ApproxMC. If a rho is not enumerable under enumerationLimit, the default behavior is to fail fast
 * with a clear exception so the benchmark does not silently switch to a different counting
 * semantics.
 */
public final class RoaringBitmapResidualSupport {

  public interface Backend {
    boolean isTableReplicated(int tableNo);

    void addEdge(
        GraphVertex vertex, GraphEdge edge, LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph);
  }

  public enum NonEnumerablePolicy {
    /** Throw an exception when a rho cannot be materialized exactly. */
    FAIL_FAST,
    /** Mark the rho as remote and skip exact edge construction for it. */
    MARK_REMOTE_AND_CONTINUE
  }

  private static final class IndexedRho {
    final GraphVertex vertex;
    final VertexRho rho;
    final VertexPhi phi;
    final Roaring64NavigableMap residual;

    IndexedRho(GraphVertex vertex, VertexRho rho, VertexPhi phi, Roaring64NavigableMap residual) {
      this.vertex = vertex;
      this.rho = rho;
      this.phi = phi;
      this.residual = residual;
    }
  }

  private final Backend backend;
  private final boolean replicationEnabled;

  /** Maximum number of input assignments materialized per rho. */
  public long enumerationLimit = 50_000_000L;

  /** What to do when enumeration is impossible or exceeds enumerationLimit. */
  public NonEnumerablePolicy nonEnumerablePolicy = NonEnumerablePolicy.FAIL_FAST;

  /** table -> old residual owners */
  private final HashMap<String, ArrayList<IndexedRho>> rhosByTable = new HashMap<>();

  /** rhoKey -> exact output item set. Residuals are cloned from this cache. */
  private final HashMap<String, Roaring64NavigableMap> originalBitmapCache = new HashMap<>();

  private final HashMap<String, Expr> exprCache = new HashMap<>();

  public long addVertexCalls = 0L;
  public long enumeratedRhos = 0L;
  public long enumerationAssignments = 0L;
  public long originalBitmapCacheHits = 0L;
  public long originalBitmapCacheMisses = 0L;
  public long nonEnumerableRhos = 0L;
  public long indexedRhos = 0L;
  public long indexedTables = 0L;
  public long candidateComparisons = 0L;
  public long positiveEdges = 0L;
  public long zeroOverlaps = 0L;
  public long emptyCandidateTables = 0L;
  public long replicatedSkipped = 0L;
  public long remoteBreaks = 0L;
  public long roaringAnds = 0L;
  public long roaringAndNots = 0L;
  public long totalEdgeWeight = 0L;
  public long totalVertexWeight = 0L;

  /** Timing counters for identifying the next bottleneck. */
  public long bitmapMaterializationMs = 0L;

  public long edgeIntersectionMs = 0L;
  public long residualSubtractionMs = 0L;
  public long addVertexMs = 0L;

  /** Exact ownership accounting invariant. */
  public long ownershipChecks = 0L;

  public long ownershipFailures = 0L;
  public long maxOwnershipDelta = 0L;

  public RoaringBitmapResidualSupport(Backend backend, boolean replicationEnabled) {
    this.backend = backend;
    this.replicationEnabled = replicationEnabled;
  }

  public void reset() {
    rhosByTable.clear();
    originalBitmapCache.clear();
    exprCache.clear();
    resetStats();
  }

  public void resetStats() {
    addVertexCalls = 0L;
    enumeratedRhos = 0L;
    enumerationAssignments = 0L;
    originalBitmapCacheHits = 0L;
    originalBitmapCacheMisses = 0L;
    nonEnumerableRhos = 0L;
    indexedRhos = 0L;
    indexedTables = 0L;
    candidateComparisons = 0L;
    positiveEdges = 0L;
    zeroOverlaps = 0L;
    emptyCandidateTables = 0L;
    replicatedSkipped = 0L;
    remoteBreaks = 0L;
    roaringAnds = 0L;
    roaringAndNots = 0L;
    totalEdgeWeight = 0L;
    totalVertexWeight = 0L;
    bitmapMaterializationMs = 0L;
    edgeIntersectionMs = 0L;
    residualSubtractionMs = 0L;
    addVertexMs = 0L;
    ownershipChecks = 0L;
    ownershipFailures = 0L;
    maxOwnershipDelta = 0L;
  }

  public String liveStats() {
    return "mode=roaringBitmapExact"
        + " addVertexCalls="
        + addVertexCalls
        + " enumeratedRhos="
        + enumeratedRhos
        + " enumAssignments="
        + enumerationAssignments
        + " nonEnumerable="
        + nonEnumerableRhos
        + " bitmapCache="
        + originalBitmapCacheHits
        + "/"
        + (originalBitmapCacheHits + originalBitmapCacheMisses)
        + " bitmapCacheEntries="
        + originalBitmapCache.size()
        + " indexedTables="
        + rhosByTable.size()
        + " indexedRhos="
        + indexedRhos
        + " candidates="
        + candidateComparisons
        + " roaringAnds="
        + roaringAnds
        + " roaringAndNots="
        + roaringAndNots
        + " edges="
        + positiveEdges
        + " zeroOverlaps="
        + zeroOverlaps
        + " emptyCandidateTables="
        + emptyCandidateTables
        + " replicatedSkipped="
        + replicatedSkipped
        + " remoteBreaks="
        + remoteBreaks
        + " totalEdgeWeight="
        + totalEdgeWeight
        + " totalVertexWeight="
        + totalVertexWeight
        + " materializeMs="
        + bitmapMaterializationMs
        + " edgeAndMs="
        + edgeIntersectionMs
        + " andNotMs="
        + residualSubtractionMs
        + " addVertexMs="
        + addVertexMs
        + " ownershipChecks="
        + ownershipChecks
        + " ownershipFailures="
        + ownershipFailures
        + " maxOwnershipDelta="
        + maxOwnershipDelta;
  }

  /**
   * Materializes a rho for split analysis. The returned bitmap is a clone and may be mutated by the
   * caller. This intentionally shares the same original bitmap cache as edge construction so
   * analyseTables can warm the cache.
   */
  public Roaring64NavigableMap materializeForAnalysis(VertexRho rho, VertexPhi phi) {
    return getOriginalBitmap(rho, phi).clone();
  }

  // Intersection is read-only. Avoid cloning both cached sets for every pair.
  boolean intersects(Pair<VertexRho, VertexPhi> a, Pair<VertexRho, VertexPhi> b) {
    return a.getKey().getTable().equals(b.getKey().getTable())
        && Roaring64NavigableMap.intersects(
            getOriginalBitmap(a.getKey(), a.getValue()),
            getOriginalBitmap(b.getKey(), b.getValue()));
  }

  public boolean canMaterialize(VertexRho rho, VertexPhi phi) {
    return canEnumerate(rho, phi);
  }

  public void addVertex(
      GraphVertex newVertex, LinkedHashMap<GraphVertex, ArrayList<GraphEdge>> graph) {
    long addVertexStart = System.currentTimeMillis();
    addVertexCalls++;
    ArrayList<GraphEdge> foundEdges = new ArrayList<>();
    LinkedHashMap<VertexRho, VertexPhi> newRhos = newVertex.getSigma().getRhos();

    // A key accessed twice by one profile contributes once, including remote keys.
    Map<String, Roaring64NavigableMap> seen = new HashMap<>();
    for (Map.Entry<VertexRho, VertexPhi> entry : newRhos.entrySet()) {
      VertexRho newRho = entry.getKey();
      VertexPhi newPhi = entry.getValue();
      String table = newRho.getTable();

      Roaring64NavigableMap newResidual;
      try {
        newResidual = getOriginalBitmap(newRho, newPhi).clone();
      } catch (NonEnumerableRhoException e) {
        nonEnumerableRhos++;
        if (nonEnumerablePolicy == NonEnumerablePolicy.MARK_REMOTE_AND_CONTINUE) {
          newRho.setNoItems(0);
          newRho.setRemote();
          continue;
        }
        throw e;
      }

      Roaring64NavigableMap previous =
          seen.computeIfAbsent(table, ignored -> new Roaring64NavigableMap());
      newResidual.andNot(previous);
      previous.or(newResidual);
      int originalCardinalityForInvariant = newResidual.getIntCardinality();
      int chargedCardinalityForInvariant = 0;
      newRho.setNoItems(originalCardinalityForInvariant);

      if (newResidual.isEmpty()) {
        checkOwnershipInvariant(
            originalCardinalityForInvariant,
            chargedCardinalityForInvariant,
            newResidual.getIntCardinality());
        newRho.setRemote();
        continue;
      }

      if (isReplicatedTable(table)) {
        replicatedSkipped++;
        checkOwnershipInvariant(
            originalCardinalityForInvariant,
            chargedCardinalityForInvariant,
            newResidual.getIntCardinality());
        continue;
      }

      ArrayList<IndexedRho> candidates = rhosByTable.get(table);
      if (candidates == null || candidates.isEmpty()) {
        emptyCandidateTables++;
        // Still index this new residual below: it owns all its items.
        storeResidualForLater(newVertex, newRho, newPhi, newResidual);
        checkOwnershipInvariant(
            originalCardinalityForInvariant,
            chargedCardinalityForInvariant,
            newResidual.getIntCardinality());
        continue;
      }

      for (IndexedRho old : candidates) {
        if (newResidual.isEmpty()) {
          remoteBreaks++;
          break;
        }
        if (old.rho.isRemote() || old.residual.isEmpty()) continue;

        candidateComparisons++;
        roaringAnds++;
        long edgeStart = System.currentTimeMillis();
        Roaring64NavigableMap overlap = Roaring64NavigableMap.and(newResidual, old.residual);
        int edgeWeight = overlap.getIntCardinality();
        edgeIntersectionMs += System.currentTimeMillis() - edgeStart;

        if (edgeWeight == 0) {
          zeroOverlaps++;
          continue;
        }

        positiveEdges++;
        totalEdgeWeight += edgeWeight;
        foundEdges.add(
            new GraphEdge(newVertex.getVertexID(), old.vertex.getVertexID(), edgeWeight));

        roaringAndNots++;
        chargedCardinalityForInvariant += edgeWeight;
        long subtractStart = System.currentTimeMillis();
        newResidual.andNot(overlap);
        residualSubtractionMs += System.currentTimeMillis() - subtractStart;
        newRho.setNoItems(newResidual.getIntCardinality());

        if (newResidual.isEmpty()) {
          newRho.setRemote();
          break;
        }
      }

      if (!newResidual.isEmpty()) {
        storeResidualForLater(newVertex, newRho, newPhi, newResidual);
      }
      checkOwnershipInvariant(
          originalCardinalityForInvariant,
          chargedCardinalityForInvariant,
          newResidual.getIntCardinality());
    }

    int vertexWeight = computeVertexWeight(newRhos);
    totalVertexWeight += vertexWeight;

    graph.put(newVertex, new ArrayList<>());
    for (GraphEdge edge : foundEdges) {
      backend.addEdge(newVertex, edge, graph);
    }
    newVertex.setVertexWeight(vertexWeight);
    addVertexMs += System.currentTimeMillis() - addVertexStart;
  }

  private void checkOwnershipInvariant(
      int originalCardinality, int chargedCardinality, int residualCardinality) {
    ownershipChecks++;
    long delta =
        Math.abs(
            (long) originalCardinality - ((long) chargedCardinality + (long) residualCardinality));
    if (delta != 0L) {
      ownershipFailures++;
      if (delta > maxOwnershipDelta) maxOwnershipDelta = delta;
    }
  }

  private void storeResidualForLater(
      GraphVertex vertex, VertexRho rho, VertexPhi phi, Roaring64NavigableMap residual) {
    if (rho.isRemote()) return;
    String table = rho.getTable();
    if (isReplicatedTable(table)) return;
    if (residual == null || residual.isEmpty()) return;
    rhosByTable
        .computeIfAbsent(table, ignored -> new ArrayList<>())
        .add(new IndexedRho(vertex, rho, phi, residual.clone()));
    indexedRhos++;
    indexedTables = rhosByTable.size();
  }

  private int computeVertexWeight(LinkedHashMap<VertexRho, VertexPhi> rhos) {
    int vertexWeight = 0;
    for (Map.Entry<VertexRho, VertexPhi> entry : rhos.entrySet()) {
      vertexWeight = Math.addExact(vertexWeight, Math.max(0, entry.getKey().getNoItems()));
    }
    return vertexWeight;
  }

  private boolean isReplicatedTable(String table) {
    if (!replicationEnabled) return false;
    return backend.isTableReplicated(Integer.parseInt(table));
  }

  private Roaring64NavigableMap getOriginalBitmap(VertexRho rho, VertexPhi phi) {
    String key = rhoKey(rho, phi);
    Roaring64NavigableMap cached = originalBitmapCache.get(key);
    if (cached != null) {
      originalBitmapCacheHits++;
      return cached;
    }
    originalBitmapCacheMisses++;
    long materializeStart = System.currentTimeMillis();
    Roaring64NavigableMap bitmap = rhoToBitmap(rho, phi);
    bitmap.runOptimize();
    bitmapMaterializationMs += System.currentTimeMillis() - materializeStart;
    originalBitmapCache.put(key, bitmap);
    return bitmap;
  }

  private Roaring64NavigableMap rhoToBitmap(VertexRho rho, VertexPhi phi) {
    if (!canEnumerate(rho, phi)) {
      throw new NonEnumerableRhoException(rho, phi, enumerationLimit);
    }

    String rhoString = rho.getRho();
    String expr = rhoString.substring(rhoString.indexOf(">") + 1).trim();
    Expr ast = exprCache.computeIfAbsent(expr, KeyExpression::parseRhoExpr);

    ArrayList<String> vars = new ArrayList<>(rho.getVariables());
    Collections.sort(vars);

    Roaring64NavigableMap bitmap = new Roaring64NavigableMap();
    enumerateAssignments(rho, ast, phi, vars, 0, new HashMap<String, Long>(), bitmap);
    enumeratedRhos++;
    return bitmap;
  }

  private boolean canEnumerate(VertexRho rho, VertexPhi phi) {
    if (rho == null || phi == null || phi.getPhi() == null) return false;
    long product = 1L;
    for (String var : rho.getVariables()) {
      Pair<Integer, Integer> range = phi.getPhi().get(var);
      if (range == null) return false;
      long size = (long) range.getValue() - (long) range.getKey() + 1L;
      if (size <= 0L) return false;
      if (product > enumerationLimit / size) return false;
      product *= size;
    }
    return product <= enumerationLimit;
  }

  private void enumerateAssignments(
      VertexRho rho,
      Expr ast,
      VertexPhi phi,
      ArrayList<String> vars,
      int index,
      HashMap<String, Long> assignment,
      Roaring64NavigableMap bitmap) {
    if (index == vars.size()) {
      long rawValue = ast.eval(assignment);
      if (!passesTableSplit(rho, rawValue)) return;
      if (rawValue < 0) throw new IllegalArgumentException("Negative item ID: " + rawValue);
      bitmap.addLong(rawValue);
      enumerationAssignments++;
      return;
    }

    String var = vars.get(index);
    Pair<Integer, Integer> range = phi.getPhi().get(var);
    if (range == null) {
      throw new IllegalStateException(
          "Missing phi range for variable: " + var + " in rho " + rho.getRho());
    }

    for (long value = range.getKey(); value <= range.getValue(); value++) {
      assignment.put(var, (long) value);
      enumerateAssignments(rho, ast, phi, vars, index + 1, assignment, bitmap);
    }
    assignment.remove(var);
  }

  private boolean passesTableSplit(VertexRho rho, long rawValue) {
    if (!rho.tableSplitExists()) return true;
    long lower = rho.getLowerTableLimit();
    long upperExclusive = rho.getUpperTableLimit();
    return rawValue >= lower && rawValue < upperExclusive;
  }

  private String rhoKey(VertexRho rho, VertexPhi phi) {
    return rho.getRho()
        + "|phi="
        + phi.getPhiAsString()
        + "|tableSplit="
        + rho.tableSplitExists()
        + "|lower="
        + rho.getLowerTableLimit()
        + "|upper="
        + rho.getUpperTableLimit();
  }

  public static final class NonEnumerableRhoException extends RuntimeException {
    NonEnumerableRhoException(VertexRho rho, VertexPhi phi, long limit) {
      super(
          "Rho cannot be enumerated within bitmapEnumerationLimit="
              + limit
              + ": rho="
              + (rho == null ? "null" : rho.getRho())
              + ", phi="
              + (phi == null ? "null" : phi.getPhiAsString()));
    }
  }
}
