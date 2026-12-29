# SymbPart

SymbPart plans how to distribute keys across a cluster. If a transaction
frequently touches two keys together, placing them on the same node can
avoid a cross-node operation. SymbPart estimates those relationships from
symbolic descriptions of transaction code before collecting a runtime trace.

[Paper at ACM Middleware 2026](https://doi.org/10.1145/3801927.3858644) ·
[How the planner works](docs/planner.md) · [Experiments and limitations](docs/experiments.md)

**SymbPart: Efficient Key-Value Store Partitioning via Symbolic Execution**
Francisco Rola, Antti Hyvärinen, Paolo Romano and Miguel Matos

This Java implementation reads saved symbolic execution profiles for TPC-C
and RUBiS, builds a weighted graph, and passes it to METIS. It includes
two counting backends and legacy Infinispan and Schism experiment code.

## Try it locally

Use Linux or Ubuntu on WSL with JDK 21, Maven and Make. From the repository
root, run the following commands. Maven downloads dependencies on the first run.

```bash
sudo apt update
sudo apt install -y openjdk-21-jdk maven make
make test
make demo
```

The demo uses three profiles on one table. They access keys 0–4, 3–7 and
4–9 respectively. The first profile owns key 4. Even though the second
profile also accesses it, the third profile charges that overlap only once.

```text
Profile 1 owns 5 keys
Profile 2 owns 3 keys
  shares 2 with profile 1
Profile 3 owns 2 keys
  shares 1 with profile 1
  shares 3 with profile 2
```

The demo writes [METIS](https://github.com/KarypisLab/METIS) input to
`target/symbpart/demo.txt`. It runs without a cluster or native tools.

## Plan a workload

The bundled executables target x86-64 Linux. Install their runtime libraries
before running the native examples.

```bash
sudo apt install -y libmetis5 libgmp-dev
make tpcc WAREHOUSES=1 PARTS=2 OUTPUT=target/tpcc
make rubis PARTS=2 OUTPUT=target/rubis
head target/tpcc/vertices.tsv
```

Each output directory contains the weighted graph (`metis.txt`), its
partition assignments (`metis.txt.part.<parts>`) and a readable map from
each vertex to its profile, weight, partition and bounds (`vertices.tsv`).
The default directory is `target/symbpart`. Give each run its own directory
to keep the results. Throughput needs a separate deployment.

Run `make regression` to compare both graphs and assignments against
the [reference files](tests/fixtures/). Run `make schism-smoke` for two
small, seeded examples of the [trace-based baseline](docs/experiments.md#schism).

## Compare counting backends

| Backend | How it works | When to use it |
| --- | --- | --- |
| `bitmap` (default) | Evaluates bounded expressions and stores distinct keys in 64-bit Roaring bitmaps | Exact counts on enumerable inputs |
| `solver` (optional) | Checks overlaps with OpenSMT and estimates distinct keys with ApproxMC | Studying symbolic counting on small cases first |

```bash
make test-solver
make demo-solver
```

The solver requires the **modified OpenSMT** that exports annotated CNF.
The repository includes an executable. A stock OpenSMT installation may
lack that extension. See [solver configuration](docs/planner.md#solver-configuration)
before running large experiments.

## Read the code

| Question | Starting point |
| --- | --- |
| What does the command line accept? | [Artifact](src/thesis/Artifact.java) |
| What do saved profiles look like? | [TPC-C](profiles/tpcc/) and [RUBiS](profiles/rubis/) |
| Where are key ranges defined? | [WorkloadSchema](src/thesis/WorkloadSchema.java) and [ProfileNormalizer](src/thesis/ProfileNormalizer.java) |
| How are profiles split? | [GraphBuilder](src/thesis/GraphBuilder.java) and [NewSplitter](src/thesis/NewSplitter.java) |
| How do both paths interpret a key? | [KeyExpression](src/thesis/KeyExpression.java) |
| How is ownership assigned? | [Bitmap](src/thesis/RoaringBitmapResidualSupport.java) and [solver](src/thesis/SolverResidualSupport.java) |
| How do METIS rows become assignments? | [Partitioner](src/thesis/Partitioner.java) |
| How are results checked? | [Graph tests](tests/thesis/GraphTest.java) and [counting tests](tests/thesis/CountingTest.java) |

## Research context

The [paper](https://doi.org/10.1145/3801927.3858644) describes symbolic
execution, projected counting and the evaluation on a distributed deployment.
This checkout starts from saved profiles. Its default bitmap path and the
optional solver integration are maintained implementations. See the
[experiment notes](docs/experiments.md) for differences from the paper.
