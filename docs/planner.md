# From transaction profiles to partitions

1. [SEParser](../src/thesis/SEParser.java) reads saved paths and read/write sets.
   [ProfileNormalizer](../src/thesis/ProfileNormalizer.java) normalizes workload-specific
   accesses. A rho is a table and key expression. A phi supplies input bounds.
2. [NewSplitter](../src/thesis/NewSplitter.java) chooses input or table splits.
   Each resulting vertex gets a one-based ID local to the graph. Input ranges
   include both ends. Table splits exclude the upper end.
3. For each table, earlier vertices keep ownership of shared keys. Within a
   profile, the same key contributes once. A later profile adds a weighted
   edge to each earlier owner and keeps the remaining keys. Replicated
   tables skip cross-vertex edges.
4. Vertex weights count locally owned keys. Edge weights count shared keys.
   The writer combines edges between a pair and emits both directions in
   METIS format. The header records the number of vertices, the number of
   undirected edges and the weight flags.
5. [Partitioner](../src/thesis/Partitioner.java) runs gpmetis and validates
   the number of rows and the partition IDs. Row one corresponds to the
   first split vertex. The original profiles can have different cardinality.

## Reading a plan

Each line of `vertices.tsv` after the header corresponds to a METIS row.
Vertex and profile IDs start at one. Partitions start at zero. The bounds
column lists inclusive ranges joined by AND. A name such as `#9` denotes a
table key range. Internally the table filter uses an exclusive upper limit.
Use this file for compound conditions. The legacy `getPartLogic()` map
stores individual splits and can lose their grouping.

`make tpcc PROFILES=profiles OUTPUT=target/run1` loads the five files in
`profiles/tpcc` in the order specified by [GraphBuilder](../src/thesis/GraphBuilder.java).
An alternate profile root must preserve the workload subdirectories, filenames
and symbolic variable conventions. [WorkloadSchema](../src/thesis/WorkloadSchema.java)
keeps the fixed key encoding separate from run settings.

| JVM property | Default | Meaning |
| --- | --- | --- |
| `symbpart.profiles` | `profiles` | Input root |
| `symbpart.output` | `target/symbpart` | Output directory |
| `symbpart.enumerationLimit` | 50000000 | Bitmap input assignments per formula |
| `symbpart.tableSplitFactor` | 2 | Target sections per selected table, capped by its range |
| `symbpart.metisTimeoutSeconds` | 300 | Time limit per gpmetis process |

For example, the following uses three table sections where possible.

```bash
mvn compile exec:java -Dexec.args="plan tpcc 1 2" -Dsymbpart.tableSplitFactor=3 -Dsymbpart.output=target/three
```

## Bitmap path

The expression evaluator supports integer constants, variables, parentheses,
addition, subtraction and multiplication. Use nonnegative input bounds and
expressions that produce nonnegative keys within signed 64-bit range.
Graph weights must fit a signed 32-bit integer.

The default enumeration limit is 50 million input assignments per formula.
The planner fails when a required formula exceeds that limit. The limit
does not bound memory across the entire graph. Reduce the workload or
explicitly choose the solver if enumeration is impractical.

## Solver configuration

[ProjectedCounter](../src/thesis/ProjectedCounter.java) gives each access
fresh input variables and shares a single 64-bit item variable. It asks
OpenSMT whether two accesses overlap. For counting it names the item,
requests annotated DIMACS output and checks the projection before starting
ApproxMC. The projection counts different keys even when several input
assignments produce the same key.

The solver first excludes duplicate keys within a profile. For each earlier
owner in turn it estimates how many keys overlap the union of the owners
seen so far. The increase over the previous count becomes the edge weight.
Estimates are bounded by the current formula's remaining key count.
Differencing estimates can introduce error, especially for small edges.
The per-query ApproxMC settings do not give a graph-wide error bound.

| Java property | Default |
| --- | --- |
| `symbpart.backend` | `bitmap` |
| `symbpart.opensmt` | `resources/opensmt` |
| `symbpart.approxmc` | `resources/approxmc` |
| `symbpart.gpmetis` | `resources/gpmetis` |
| `symbpart.timeoutSeconds` | 60 per solver process |

ApproxMC defaults to `symbpart.epsilon=0.8` and `symbpart.delta=0.2`.
Both overrides must be strictly between zero and one. Each query uses a private
temporary directory. Timeouts, malformed results, missing projection
annotations and OpenSMT parser errors stop the run. There is no automatic
fallback to a different backend.

```bash
mvn compile exec:java -Dexec.args=demo -Dsymbpart.backend=solver
mvn compile exec:java -Dexec.args="plan tpcc 1 2" \\
  -Dsymbpart.backend=solver -Dsymbpart.timeoutSeconds=300
```

The second command may be very slow. Even a small warehouse count can
require many solver processes. A timeout applies to one invocation. It
does not constrain the duration of a complete plan.
