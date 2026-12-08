package com.github.skac112.euler.traverse.focus

import cats.Id
import com.github.skac112.euler.GraphView.Direction
import com.github.skac112.euler.traverse.focus.FocusGraph.TraverseOptions
import utest.*

object FocusGraphTest extends TestSuite {
  type FG = FocusGraph[String, String, String, String, Id]

  val openOptions = TraverseOptions(0.5, 0.0, 0.0, Direction.BIDIRECT)

  def graph(nodes: Seq[String], edges: (String, String, String, Double)*): TestWeightedGraphView =
    TestWeightedGraphView(nodes.map(_ -> 1.0).toMap, edges.toVector)

  def run(gv: TestWeightedGraphView, start: String = "S", options: TraverseOptions = openOptions): FG =
    FocusGraph.traverse[String, String, String, String, Id](gv, start, options)

  def nodeFocus(fg: FG, id: String): Double = fg.nodeById(id).get.data.focus
  def edgeFocus(fg: FG, id: String): Double = fg.edgeById(id).get.data.focus
  def nodeDepth(fg: FG, id: String): Int = fg.nodeById(id).get.data.depth
  def approx(a: Double, b: Double): Boolean = math.abs(a - b) < 1e-9

  val tests = Tests {
    test("basic layered traversal and focus computation") {
      val gv = graph(
        Seq("S", "A", "B", "C"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 1.0),
        ("e3", "A", "C", 1.0))
      val fg = run(gv)
      assert(fg.nodeCount == 4)
      assert(fg.edgeCount == 3)
      assert(nodeDepth(fg, "S") == 0)
      assert(nodeDepth(fg, "A") == 1)
      assert(nodeDepth(fg, "B") == 1)
      assert(nodeDepth(fg, "C") == 2)
      assert(approx(nodeFocus(fg, "S"), 1.0))
      assert(approx(nodeFocus(fg, "A"), 0.25))
      assert(approx(nodeFocus(fg, "B"), 0.25))
      assert(approx(nodeFocus(fg, "C"), 0.125))
      assert(approx(edgeFocus(fg, "e1"), 0.25))
      assert(approx(edgeFocus(fg, "e2"), 0.25))
      assert(approx(edgeFocus(fg, "e3"), 0.125))
      assert(fg.nodeById("A").get.data.baseNode == com.github.skac112.euler.GraphView.NodeInfo[String, String]("A", "A"))
      assert(fg.edgeById("e1").get.data.baseEdge == com.github.skac112.euler.GraphView.EdgeInfo[String, String, String]("e1", "e1", "S", "A"))
    }

    test("same layer edges are included with their layer depth") {
      val gv = graph(
        Seq("S", "A", "B"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 1.0),
        ("e3", "A", "B", 1.0))
      val fg = run(gv)
      assert(fg.nodeCount == 3)
      assert(fg.edgeCount == 3)
      assert(fg.edgeById("e3").get.data.depth == 1)
      assert(approx(nodeFocus(fg, "A"), 0.25))
      assert(approx(nodeFocus(fg, "B"), 0.25))
      assert(approx(edgeFocus(fg, "e3"), 0.125))
    }

    test("direction controls traversal") {
      val gv = graph(
        Seq("S", "A", "B"),
        ("e1", "S", "A", 1.0),
        ("e2", "A", "B", 1.0))
      val forward = run(gv, options = openOptions.copy(direction = Direction.FORWARD))
      assert(forward.nodeCount == 3)
      assert(forward.edgeCount == 2)
      assert(nodeDepth(forward, "B") == 2)
      assert(forward.edges("A", Direction.FORWARD).map(_.id) == Set("e2"))
      assert(forward.edges("A", Direction.BACKWARD).map(_.id) == Set("e1"))
      assert(forward.edges("A", Direction.BIDIRECT).map(_.id) == Set("e1", "e2"))

      val backwardFromStart = run(gv, options = openOptions.copy(direction = Direction.BACKWARD))
      assert(backwardFromStart.nodeCount == 1)
      assert(backwardFromStart.edgeCount == 0)

      val backwardFromEnd = run(gv, "B", openOptions.copy(direction = Direction.BACKWARD))
      assert(backwardFromEnd.nodeCount == 3)
      assert(nodeDepth(backwardFromEnd, "B") == 0)
      assert(nodeDepth(backwardFromEnd, "A") == 1)
      assert(nodeDepth(backwardFromEnd, "S") == 2)
    }

    test("zero preliminary focus yields zero focuses") {
      val gv = graph(Seq("S", "A"), ("e1", "S", "A", 0.0))
      val fg = run(gv)
      assert(fg.nodeCount == 2)
      assert(fg.edgeCount == 1)
      assert(approx(nodeFocus(fg, "A"), 0.0))
      assert(approx(edgeFocus(fg, "e1"), 0.0))
    }

    test("layer cutoff eliminates weak nodes and incident edges") {
      val gv = graph(
        Seq("S", "A", "B"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 0.1))
      val fg = run(gv, options = TraverseOptions(0.5, 0.2, 0.0, Direction.BIDIRECT))
      assert(fg.nodeCount == 2)
      assert(fg.edgeCount == 1)
      assert(fg.nodeById("B").isEmpty)
      assert(fg.edgeById("e2").isEmpty)
      assert(approx(nodeFocus(fg, "A"), 0.25))
      assert(approx(edgeFocus(fg, "e1"), 0.25))

      val emptyLayer = run(gv, options = TraverseOptions(0.5, 0.5, 0.0, Direction.BIDIRECT))
      assert(emptyLayer.nodeCount == 1)
      assert(emptyLayer.edgeCount == 0)
    }

    test("layer cutoff keeps the last connection of a node") {
      val gv = TestWeightedGraphView(
        Map("S" -> 1.0, "A" -> 1.0),
        (1 to 10).map(i => (s"e$i", "S", "A", 1.0)).toVector)
      val fg = run(gv, options = TraverseOptions(0.5, 0.2, 0.0, Direction.BIDIRECT))
      assert(fg.nodeCount == 2)
      assert(fg.edgeCount == 1)
      assert(fg.nodeById("A").nonEmpty)
    }

    test("pruning removes a redundant edge") {
      val gv = graph(
        Seq("S", "A"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "A", 0.1))
      val fg = run(gv, options = TraverseOptions(0.5, 0.0, 0.1, Direction.BIDIRECT))
      assert(fg.nodeCount == 2)
      assert(fg.edgeCount == 1)
      assert(fg.edgeById("e2").isEmpty)
      assert(fg.edgeById("e1").nonEmpty)
    }

    test("pruning keeps the last connection of a retained node") {
      val nodes = Seq("S", "A") ++ (1 to 10).map(i => s"e$i").map(_ => "A") // placeholder, replaced below
      val gv = TestWeightedGraphView(Map("S" -> 1.0, "A" -> 1.0), (1 to 10).map(i => (s"e$i", "S", "A", 1.0)).toVector)
      val fg = run(gv, options = TraverseOptions(0.5, 0.0, 0.2, Direction.BIDIRECT))
      assert(fg.nodeCount == 2)
      assert(fg.edgeCount == 1)
      assert(fg.nodeById("A").nonEmpty)
    }

    test("pruning removes leaves but keeps a low focus node on a sole path") {
      val nodes = Seq("S", "A", "B") ++ (1 to 10).map(i => s"C$i")
      val edges = Vector(("eSA", "S", "A", 1.0), ("eAB", "A", "B", 3.0)) ++
        (1 to 10).map(i => (s"eC$i", "S", s"C$i", 1.0))
      val gv = TestWeightedGraphView(nodes.map(_ -> 1.0).toMap, edges)
      val fg = run(gv, options = TraverseOptions(0.5, 0.0, 0.06, Direction.BIDIRECT))
      assert(fg.nodeById("A").nonEmpty)
      assert(fg.nodeById("B").nonEmpty)
      assert(fg.nodeById("C1").isEmpty)
      assert(fg.edgeById("eSA").nonEmpty)
      assert(fg.edgeById("eAB").nonEmpty)
      assert(fg.edgeById("eC1").isEmpty)
      assert(fg.nodeCount == 3)
      assert(fg.edgeCount == 2)
    }

    test("missing start node yields an empty graph") {
      val gv = graph(Seq("S", "A"), ("e1", "S", "A", 1.0))
      val fg = run(gv, "missing")
      assert(fg.nodeCount == 0)
      assert(fg.edgeCount == 0)
    }

    test("invalid options are rejected") {
      val gv = graph(Seq("S", "A"), ("e1", "S", "A", 1.0))
      intercept[IllegalArgumentException] {
        run(gv, options = TraverseOptions(1.0, 0.0, 0.0, Direction.BIDIRECT))
      }
      intercept[IllegalArgumentException] {
        run(gv, options = TraverseOptions(0.5, -1.0, 0.0, Direction.BIDIRECT))
      }
      intercept[IllegalArgumentException] {
        run(gv, options = TraverseOptions(0.5, 0.0, -1.0, Direction.BIDIRECT))
      }
    }

    test("node and edge designators work") {
      val gv = graph(
        Seq("S", "A", "B", "C"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 1.0),
        ("e3", "A", "C", 1.0))
      val fg = run(gv)
      assert(approx(fg.getNodeWeight("A"), nodeFocus(fg, "A")))
      assert(approx(fg.getNodeWeight(fg.nodeById("A").get), nodeFocus(fg, "A")))
      assert(approx(fg.getEdgeWeight("e1"), edgeFocus(fg, "e1")))
      assert(approx(fg.getEdgeWeight(fg.edgeById("e1").get), edgeFocus(fg, "e1")))
    }

    test("default maxAnalyzedNodes and unlimited values") {
      assert(FocusGraph.defaultTraverseOptions.maxAnalyzedNodes == 1000)
      assert(FocusGraph.defaultTraverseOptions.focusDivisionFactor == 1.0)
      assert(FocusGraph.defaultTraverseOptions.addDebugInfo == false)
      assert(FocusGraph.defaultTraverseOptions.skipPruning == false)
      val gv = graph(
        Seq("S", "A", "B", "C"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 1.0),
        ("e3", "A", "C", 1.0))
      val full = run(gv)
      val zero = run(gv, options = openOptions.copy(maxAnalyzedNodes = 0))
      val negative = run(gv, options = openOptions.copy(maxAnalyzedNodes = -5))
      assert(zero.nodeCount == full.nodeCount)
      assert(zero.edgeCount == full.edgeCount)
      assert(negative.nodeCount == full.nodeCount)
      assert(negative.edgeCount == full.edgeCount)
    }

    test("maxAnalyzedNodes equal to one analyzes only start") {
      val gv = graph(
        Seq("S", "A", "B", "C"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 1.0),
        ("e3", "A", "C", 1.0))
      val fg = run(gv, options = openOptions.copy(maxAnalyzedNodes = 1, addDebugInfo = true))
      assert(fg.nodeCount == 3)
      assert(fg.edgeCount == 2)
      assert(fg.nodeById("C").isEmpty)
      assert(fg.edgeById("e3").isEmpty)
      val d = fg.debugInfo.get
      assert(d.analyzedNodes == 1)
      assert(d.analyzedEdges == 2)
      assert(d.traversal.layers.size == 2)
      assert(d.traversal.layers(0).edgeCount == 2)
      assert(approx(d.traversal.layers(0).edgeFocusSum, 0.5))
      assert(d.traversal.layers(1).nodeCount == 2)
      assert(d.traversal.layers(1).edgeCount == 0)
      assert(approx(d.traversal.layers(1).nodeFocusSum, 0.5))
    }

    test("maxAnalyzedNodes stops mid layer and keeps focus values") {
      val gv = TestWeightedGraphView(
        Map("S" -> 1.0, "A" -> 1.0, "B" -> 1.0, "C" -> 1.0, "A1" -> 1.0, "B1" -> 1.0, "C1" -> 1.0),
        Vector(
          ("eSA", "S", "A", 1.0),
          ("eSB", "S", "B", 1.0),
          ("eSC", "S", "C", 1.0),
          ("eAA", "A", "A1", 1.0),
          ("eBB", "B", "B1", 1.0),
          ("eCC", "C", "C1", 1.0)))
      val fg = run(gv, options = openOptions.copy(maxAnalyzedNodes = 2, addDebugInfo = true))
      assert(fg.nodeCount == 5)
      assert(fg.edgeCount == 4)
      assert(fg.nodeById("B1").isEmpty)
      assert(fg.nodeById("C1").isEmpty)
      assert(fg.edgeById("eBB").isEmpty)
      assert(fg.edgeById("eCC").isEmpty)
      val d = fg.debugInfo.get
      assert(d.analyzedNodes == 2)
      assert(d.analyzedEdges == 4)
      assert(approx(d.traversal.layers(1).nodeFocusSum, 0.5))
      assert(approx(d.traversal.layers(1).edgeFocusSum, 1.0 / 12.0))
      assert(approx(d.traversal.layers(2).nodeFocusSum, 1.0 / 12.0))
    }

    test("maxAnalyzedNodes stops at layer boundary") {
      val gv = graph(
        Seq("S", "A", "A1", "X"),
        ("eSA", "S", "A", 1.0),
        ("eAA", "A", "A1", 1.0),
        ("eA1X", "A1", "X", 1.0))
      val fg = run(gv, options = openOptions.copy(maxAnalyzedNodes = 2, addDebugInfo = true))
      assert(fg.nodeCount == 3)
      assert(fg.edgeCount == 2)
      assert(fg.nodeById("X").isEmpty)
      assert(fg.edgeById("eA1X").isEmpty)
      val d = fg.debugInfo.get
      assert(d.analyzedNodes == 2)
      assert(d.analyzedEdges == 2)
    }

    test("debugInfo contains weights, counts and layers for both graphs") {
      val gv = graph(
        Seq("S", "A", "B", "C"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 1.0),
        ("e3", "A", "C", 1.0))
      val fg = run(gv, options = openOptions.copy(addDebugInfo = true))
      val d = fg.debugInfo.get
      assert(d.analyzedNodes == 4)
      assert(d.analyzedEdges == 3)
      assert(approx(d.traversal.nodeWeightMin, 1.0))
      assert(approx(d.traversal.nodeWeightMax, 1.0))
      assert(approx(d.traversal.nodeWeightAverage, 1.0))
      assert(approx(d.traversal.nodeWeightVariance, 0.0))
      assert(approx(d.traversal.edgeWeightAverage, 1.0))
      assert(d.traversal.nodeCount == 4)
      assert(d.traversal.edgeCount == 3)
      assert(d.result.nodeCount == 4)
      assert(d.result.edgeCount == 3)
      assert(d.traversal.layers.size == 3)
      assert(d.traversal.layers(0).nodeCount == 1)
      assert(d.traversal.layers(0).edgeCount == 2)
      assert(d.traversal.layers(1).nodeCount == 2)
      assert(d.traversal.layers(1).edgeCount == 1)
      assert(d.traversal.layers(2).nodeCount == 1)
      assert(d.traversal.layers(2).edgeCount == 0)
      assert(approx(d.traversal.layers(0).nodeFocusSum, 1.0))
      assert(approx(d.traversal.layers(0).edgeFocusSum, 0.5))
      assert(approx(d.traversal.layers(1).nodeFocusSum, 0.5))
      assert(approx(d.traversal.layers(1).edgeFocusSum, 0.125))
      assert(approx(d.traversal.layers(2).nodeFocusSum, 0.125))
      assert(approx(d.traversal.layers(2).edgeFocusSum, 0.0))
            assert(d.result.layers.size == 3)
      assert(approx(d.result.layers(0).nodeFocusSum, 1.0))
      assert(approx(d.result.layers(1).nodeFocusSum, 0.5))
      assert(approx(d.result.layers(2).nodeFocusSum, 0.125))
      assert(approx(d.result.layers(0).edgeFocusSum, 0.5))
      assert(approx(d.result.layers(1).edgeFocusSum, 0.125))
    }

    test("focusDivisionFactor controls focus division") {
      val gv = graph(Seq("S", "A", "B"), ("e1", "S", "A", 1.0), ("e2", "S", "B", 1.0))
      val factor1 = run(gv, options = openOptions.copy(focusDivisionFactor = 1.0))
      assert(approx(edgeFocus(factor1, "e1"), 0.25))
      assert(approx(nodeFocus(factor1, "A"), 0.25))
      val factor0 = run(gv, options = openOptions.copy(focusDivisionFactor = 0.0))
      assert(approx(edgeFocus(factor0, "e1"), 0.5))
      assert(approx(edgeFocus(factor0, "e2"), 0.5))
      assert(approx(nodeFocus(factor0, "A"), 0.5))
      intercept[IllegalArgumentException] {
        run(gv, options = openOptions.copy(focusDivisionFactor = 1.5))
      }
      intercept[IllegalArgumentException] {
        run(gv, options = openOptions.copy(focusDivisionFactor = -0.1))
      }
    }

    test("skipPruning disables the pruning stage") {
      val gv = graph(
        Seq("S", "A", "B", "C"),
        ("e1", "S", "A", 1.0),
        ("e2", "S", "B", 1.0),
        ("e3", "A", "C", 1.0))
      val options = openOptions.copy(focusCutOff = 0.2)
      val pruned = run(gv, options = options)
      assert(pruned.nodeById("C").isEmpty)
      assert(pruned.edgeById("e3").isEmpty)
      val skipped = run(gv, options = options.copy(skipPruning = true))
      assert(skipped.nodeById("C").nonEmpty)
      assert(skipped.edgeById("e3").nonEmpty)
      assert(approx(nodeFocus(skipped, "C"), 0.125))
    }

    test("debugInfo is optional and present for empty result when enabled") {
      val gv = graph(Seq("S", "A"), ("e1", "S", "A", 1.0))
      val without = run(gv)
      assert(without.debugInfo.isEmpty)
      val withDebug = run(gv, options = openOptions.copy(addDebugInfo = true))
      assert(withDebug.debugInfo.nonEmpty)
      assert(without.nodeCount == withDebug.nodeCount)
      assert(without.edgeCount == withDebug.edgeCount)
      assert(approx(nodeFocus(without, "A"), nodeFocus(withDebug, "A")))

      val empty = run(gv, "missing", openOptions.copy(addDebugInfo = true))
      assert(empty.debugInfo.nonEmpty)
      val d = empty.debugInfo.get
      assert(d.analyzedNodes == 0)
      assert(d.analyzedEdges == 0)
      assert(d.traversal.nodeCount == 0)
      assert(d.traversal.edgeCount == 0)
      assert(d.result.nodeCount == 0)
      assert(d.result.edgeCount == 0)
      assert(d.traversal.layers.isEmpty)
      assert(d.result.layers.isEmpty)
    }
  }
}
