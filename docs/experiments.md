# Experiment notes

## Which revision?

The starting snapshot for this refactor is
`704af0f5053fed96d905d8ccb648e1d828a22646`. It uses bitmap enumeration.
[An earlier splitter](https://github.com/Francisco-Rola/separtitioning/blob/fd776f5f50b3b1c836edcc833229ff6d542b41f8/src/thesis/NewSplitter.java)
invokes OpenSMT and ApproxMC directly. Neither commit has been confirmed
as the exact revision used for the published measurements.

The optional solver backend here shares the current splitter and expression
parser. It uses 64-bit keys and projects onto the resulting item. Section 3.3
of the paper describes input projection and exclusion predicates. The
current implementation uses cumulative overlap counts. Its estimates and
timings can differ from historical runs.

## Planning

Run from the repository root. Each plan has its own schema, parser and split
state. Use distinct output directories for concurrent runs. JVM properties
are process-wide. Record the revision, JDK version, backend, workload,
partition count, heap, tool versions and console log.

```bash
make tpcc WAREHOUSES=1 PARTS=2 OUTPUT=target/tpcc
make rubis PARTS=2 OUTPUT=target/rubis
make regression
```

The [fixtures](../tests/fixtures/) capture the bitmap planner immediately
before the Java refactor, on Java 21 with the bundled gpmetis. The TPC-C
case uses one warehouse (ID zero) and has 28 vertices and 90 undirected
edges. RUBiS has 12 vertices and 10 edges. The check compares both graph
bytes and two-way assignments. Other METIS builds can label partitions
differently. These files check implementation consistency only.

## Archived numeric commands

`mvn compile exec:java -Dexec.args="1 SYSTEM WORKLOAD"` selects SymbPart
(1) or Schism (2). The settings below follow the code in the starting
snapshot. **Matching numeric selectors can mean different workloads.**
Compare the settings directly before using any timing results.

| Selector | SymbPart warehouses / partitions | Schism warehouses / partitions |
| --- | --- | --- |
| 1 | 20 / 2 | 1 / 2 |
| 2 | 10 / 2 | 2 / 2 |
| 3 | 10 / 5 | 1 / 5 |
| 4 | 10 / 10 | 10 / 2 |
| 5 | 10 / 20 | 10 / 5 |
| 6 | 100 / 2 | 1 / 10 |
| 7 | RUBiS / 2 | RUBiS / 2 |

## Schism

`make schism-smoke` uses seed 17, 40 training transactions and 100 evaluation
transactions for each workload. The numeric selectors also accept overrides.

```bash
mvn compile exec:java -Dexec.args="1 2 7" -Dsymbpart.seed=17 -Dsymbpart.trainingTransactions=1000 -Dsymbpart.evaluationTransactions=10000
```

The defaults are 1,000 training transactions and 10,000 evaluation
transactions with an unseeded random stream. The trace, graph, assignments
and Weka training data go to `<output>/schism/<workload>/`. The two
workloads use the same METIS runner and J48 evaluation loop. The Weka
distribution may warn about optional MTJ matrix libraries. J48 runs without them.

This baseline changes the archived experiment. Each distinct key pair adds
one edge contribution per transaction. Training and evaluation draw successive
transactions from the same generator. A transaction is distributed if J48
predicts different partitions for any two keys. This replaces separate TPC-C
evaluation heuristics and the incomplete RUBiS classification loop. Use these
numbers for new experiments only.

## Deployment

The numeric command `2 SYSTEM WORKLOAD NODE` selects TPC-C deployments
1–3. Node IDs start at zero. Selectors 1 and 2 require two nodes, selector 3
requires five. The deployment uses archived routing rules, independent of the
planner output. It requires a configured Infinispan cluster. The default
readiness timeout is 600 seconds, measurement duration is 120 seconds and
report interval is 3,000 ms. Override them with `symbpart.readySeconds`,
`symbpart.runSeconds` and `symbpart.reportMillis`. The readiness timeout
covers polling and does not interrupt a blocking cache call.

## Files and provenance

- [profiles](../profiles/) contains inputs used by the planner. The symbolic
  execution front end that generated them is outside this checkout.
- [archive](../archive/) preserves previous graph outputs, solver examples,
  alternative inputs, build files and Schism data. These are historical
  artifacts without a verified mapping to the paper's tables.
- [resources](../resources/) contains native binaries and archived Weka and
  Wolfram J/Link JARs. Maven resolves Weka 3.8.5 independently. The Java
  sources no longer require a Mathematica installation.
  Verify the applicable redistribution terms before repackaging them.
- The [Dockerfile](../Dockerfile) builds the local checkout. On x86-64 Linux
  use `docker build -t symbpart .` and `docker run --rm symbpart`.
