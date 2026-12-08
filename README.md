# euler2

A graph library for Scala 3 with a graph-view abstraction, weighted graph views,
and focus-based traversal.

The project is cross-compiled for JVM and Scala.js.

## Table of Contents

- [What is euler2?](#what-is-euler2)
- [Features](#features)
- [Requirements](#requirements)
- [Quick Start](#quick-start)
- [Usage Example](#usage-example)
- [Focus Model](#focus-model)
- [Project Structure](#project-structure)
- [Tests](#tests)
- [OpenSpec](#openspec)
- [Publishing to Maven Central](#publishing-to-maven-central)
- [Status](#status)
- [License](#license)

## What is euler2?

`euler2` provides:

- a generic `GraphView` interface describing a graph through operations on nodes
  and edges,
- `Graph` — a graph view with finite, repeatable enumeration of elements,
- `WeightedGraphView` — a graph view with node and edge weights,
- `FocusGraph` — a traversal result graph with focus assigned to nodes and edges.

All graph operations are monadic (`M[_]`, `cats.Monad`), so the library does not
impose side effects or a concrete effect container. In tests and the simplest
use cases, `cats.Id` is enough.

## Features

- Directional edge queries: `FORWARD`, `BACKWARD`, `BIDIRECT`.
- Flexible node and edge designators: id, data, `NodeInfo` / `EdgeInfo`, index,
  or predicate.
- Cross-compilation for JVM / Scala.js.
- Layered graph traversal from a start node.
- Focus flowing through edges with a configurable `focusDecay`.
- Configurable focus division factor (`focusDivisionFactor`) for outgoing edges.
- `layerCutOff` and `focusCutOff` thresholds.
- Support for edges within the same layer.
- Consistency-preserving pruning: every remaining node must stay reachable from
  the start node.
- Optional pruning skip (`skipPruning`).
- Optional diagnostic statistics (`debugInfo`) for traversal and result graphs.

## Requirements

- JDK 17+
- sbt 1.x
- Scala 3.3.x (the project uses 3.3.0)
- optionally Node.js for running Scala.js tests

Main dependencies:

- `org.typelevel::cats-core:2.10.0`
- `com.lihaoyi::utest:0.8.2` (tests)
- `org.scalatest::scalatest:3.2.17` (JVM tests)

## Quick Start

Clone and compile:

```bash
git clone https://github.com/skac112/euler2.git
cd euler2
sbt eulerJVM/compile
sbt eulerJS/compile
```

Run the tests:

```bash
sbt eulerJVM/test
sbt eulerJS/test
```

Run the sample program:

```bash
sbt eulerJVM/run
```

## Usage Example

The following example defines a simple immutable weighted graph view and runs a
focus traversal starting from node `S`.

```scala
import cats.{Id, Monad}
import com.github.skac112.euler.WeightedGraphView
import com.github.skac112.euler.GraphView.{Direction, EdgeInfo, NodeInfo}
import com.github.skac112.euler.traverse.focus.FocusGraph
import com.github.skac112.euler.traverse.focus.FocusGraph.TraverseOptions

final case class MapGraph(
    nodes: Map[String, Double],
    edges: Vector[(String, String, String, Double)]
) extends WeightedGraphView[String, String, Id] {

  override def m: Monad[Id] = Monad[Id]

  override type NodeId = String
  override type EdgeId = String

  private val nodeInfos: Map[String, ThisNodeInfo] =
    nodes.keys.map(id => id -> NodeInfo[String, String](id, id)).toMap

  private val edgeInfos: Map[String, ThisEdgeInfo] =
    edges.map { case (id, src, dst, _) =>
      id -> EdgeInfo[String, String, String](id, id, src, dst)
    }.toMap

  private val edgeWeights: Map[String, Double] =
    edges.map { case (id, _, _, weight) => id -> weight }.toMap

  override def nodeById(id: String): Option[ThisNodeInfo] = nodeInfos.get(id)

  override def edgeById(id: String): Option[ThisEdgeInfo] = edgeInfos.get(id)

  override def edges(nd: ThisNodeDesignator, direction: Direction): Set[ThisEdgeInfo] = {
    val idOpt: Option[String] = nd match {
      case id: String => Some(id)
      case ni: NodeInfo[?, ?] => Some(ni.id.asInstanceOf[String])
      case _ => None
    }
    idOpt.map { id =>
      edgeInfos.values.filter { edge =>
        direction match {
          case Direction.FORWARD => edge.srcNode == id
          case Direction.BACKWARD => edge.dstNode == id
          case Direction.BIDIRECT => edge.srcNode == id || edge.dstNode == id
        }
      }.toSet
    }.getOrElse(Set.empty)
  }

  override def getNodeWeight(nd: ThisNodeDesignator): Double = nd match {
    case id: String => nodes.getOrElse(id, 0.0)
    case ni: NodeInfo[?, ?] => nodes.getOrElse(ni.id.asInstanceOf[String], 0.0)
    case _ => 0.0
  }

  override def getEdgeWeight(ed: ThisEdgeDesignator): Double = ed match {
    case id: String => edgeWeights.getOrElse(id, 0.0)
    case ei: EdgeInfo[?, ?, ?] => edgeWeights.getOrElse(ei.id.asInstanceOf[String], 0.0)
    case _ => 0.0
  }
}

val graph = MapGraph(
  nodes = Map("S" -> 1.0, "A" -> 1.0, "B" -> 1.0, "C" -> 1.0),
  edges = Vector(
    ("e1", "S", "A", 1.0),
    ("e2", "S", "B", 0.5),
    ("e3", "A", "C", 1.0)
  )
)

val options = TraverseOptions(
  focusDecay = 0.5,
  layerCutOff = 0.0,
  focusCutOff = 0.0,
  direction = Direction.BIDIRECT
)

val focusGraph: FocusGraph[String, String, String, String, Id] =
  FocusGraph.traverse(graph, "S", options)

println(s"nodes: ${focusGraph.nodes.size}")
println(s"edges: ${focusGraph.edges.size}")

focusGraph.nodes.values.foreach { ni =>
  println(s"${ni.id}: focus=${ni.data.focus}, depth=${ni.data.depth}")
}
```

The resulting `FocusGraph` stores:

- `FocusNodeData(focus, baseNode, depth)` for nodes,
- `FocusEdgeData(focus, baseEdge, depth)` for edges.

Result-graph identifiers are `String` values derived from base identifiers; the
original designators are available in `baseNode` / `baseEdge`.

The result graph also supports directional edge queries:

```scala
focusGraph.edges("A", Direction.FORWARD)
focusGraph.edges("A", Direction.BACKWARD)
focusGraph.edges("A", Direction.BIDIRECT)
```

## Focus Model

Traversal proceeds in layers from the start node:

- the start node has `focus = 1` and `depth = 0`,
- subsequent layers are determined by adjacency along edges matching
  `direction`,
- every node belongs to at most one layer.

Focus is computed directly; there is no layer or global normalization.

For an analyzed node with `N` considered outgoing edges leading to the next or
the same layer:

```text
focus(edge) = (focus(node) * weight(edge) * (1 - focusDecay))
              / (N ^ focusDivisionFactor)
```

The focus of a node in the next layer is:

```text
focus(node) = weight(node) * sum(focus of incident layer edges)
```

Edges connecting nodes within the same layer are included as edges of that
layer. They do not create new nodes and receive a single deterministic
contribution from one endpoint (the endpoint with the smaller identifier when
both are considered).

`TraverseOptions` parameters:

| Field | Default | Meaning |
| --- | --- | --- |
| `focusDecay` | `0.5` | Decay applied to each edge as `1 - focusDecay` |
| `layerCutOff` | `0.2` | Elimination threshold during traversal |
| `focusCutOff` | `0.3` | Elimination threshold during final pruning |
| `direction` | `BIDIRECT` | Direction in which edges are followed |
| `maxAnalyzedNodes` | `1000` | Maximum number of expanded nodes during traversal; `0` or negative disables the limit |
| `focusDivisionFactor` | `1.0` | Exponent for the number of considered edges in the divisor; range `[0, 1]` |
| `addDebugInfo` | `false` | Enables diagnostic statistics in `FocusGraph.debugInfo` |
| `skipPruning` | `false` | Skips the pruning stage; `focusCutOff` is ignored |

When `addDebugInfo` is enabled, `FocusGraph.debugInfo` is `Some(DebugInfo(...))`
with analyzed node/edge counts, node and edge counts of both graphs, weight
statistics, and per-layer focus statistics for both the traversal graph and the
result graph. Otherwise it is `None`.

Pruning proceeds from the deepest layer downwards. For every remaining node, a
path-union structure toward the start node is maintained. An element is removed
only when no remaining node loses its connection to the start. Focus values of
the remaining elements are not renormalized. Pruning can be disabled with
`skipPruning = true`.

## Project Structure

```text
shared/src/main/scala/com/github/skac112/euler/
  GraphView.scala        # graph-view abstraction and designators
  Graph.scala            # graph with node and edge enumeration
  WeightedGraphView.scala# graph view with weights
  SampleGraphView.scala  # a simple sample view
  traverse/focus/
    FocusGraph.scala     # traversal, focus, pruning, result graph
shared/src/test/scala/
  .../traverse/focus/    # utest tests
openspec/                # OpenSpec specifications and change plans
```

## Tests

Tests are cross-platform (JVM and Scala.js) and use `utest`:

```bash
sbt eulerJVM/test
sbt eulerJS/test
```

The focus traversal tests cover, among other things:

- layers and `depth`,
- the focus formula and `focusDecay`,
- `focusDivisionFactor` and its validation,
- `FORWARD`, `BACKWARD`, and `BIDIRECT` directions,
- edges within the same layer,
- `layerCutOff` for nodes and edges,
- `maxAnalyzedNodes` and partial layers,
- consistency-preserving pruning and `skipPruning`,
- debugInfo counters, counts, weights, and layers,
- designators and `edges` queries.

## OpenSpec

The project plans changes in a spec-driven workflow with OpenSpec. The plan for
the current change lives in `openspec/changes/`.

Useful commands:

```bash
openspec list
openspec show focus-graph-traverse
openspec validate focus-graph-traverse --strict
```

Once implementation is complete, the change can be archived:

```bash
openspec archive focus-graph-traverse
```

## Publishing to Maven Central

The build is configured for the Sonatype Central Portal
(<https://central.sonatype.com/>) using sbt's native Sonatype support and
`sbt-pgp`. The current release version is `2.2.0`.

Published artifacts:

- `io.github.skac112:euler_3:2.2.0` — JVM
- `io.github.skac112:euler_sjs1_3:2.2.0` — Scala.js

### One-time setup

1. Sign in to <https://central.sonatype.com/> and sign in with the GitHub account `skac112`; this associates the namespace
   `io.github.skac112`.
2. Create a GPG key (if needed) and publish its public part:

   ```bash
   gpg --gen-key
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   ```

3. Generate a Central Portal user token and store the credentials outside the
   repository, for example in `~/.sbt/sonatype_central_credentials`:

   ```text
   host=central.sonatype.com
   user=<token-username>
   password=<token-password>
   ```

   Then create `~/.sbt/1.0/credentials.sbt`:

   ```scala
   credentials += Credentials(Path.userHome / ".sbt" / "sonatype_central_credentials")
   ```

   Alternatively, set `SONATYPE_USERNAME` and `SONATYPE_PASSWORD` environment
   variables. Never commit credentials or private keys.

4. Point `sbt-pgp` at the signing key, for example in `~/.sbt/1.0/pgp.sbt`:

   ```scala
   usePgpKeyHex("<KEY_ID>")
   ```

### Release

Stage and sign the artifacts locally:

```bash
sbt +publishSigned
```

This creates a signed bundle in `target/sona-staging` and does not upload
anything. Upload it to the Central Portal:

```bash
# Upload for manual review and publish from the portal
sbt sonaUpload

# Or upload and release automatically
sbt sonaRelease
```

`sbt +publishSigned` runs both cross-project modules and produces the JVM and
Scala.js artifacts. To bump the release, update `version` in `build.sbt` before
publishing.

### Snapshots

For a snapshot build, set a `-SNAPSHOT` version:

```scala
ThisBuild / version := "2.2.1-SNAPSHOT"
```

`publishSigned` then uploads to the Central snapshots repository. Snapshot
publishing must be enabled for the namespace in the Central Portal.

## Status

The project is under active development. The public API may change between
SNAPSHOT versions. Some `GraphView` elements, such as `snakes`, are not
implemented yet.

## License

This project is licensed under the Apache License 2.0.
See <https://www.apache.org/licenses/LICENSE-2.0> for details.
