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
    test("basic layered traversal and normalization") {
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
      assert(approx(nodeFocus(fg, "A"), 1.0 / 12.0))
      assert(approx(nodeFocus(fg, "B"), 1.0 / 12.0))
      assert(approx(nodeFocus(fg, "C"), 1.0 / 12.0))
      assert(approx(edgeFocus(fg, "e1"), 1.0 / 6.0))
      assert(approx(edgeFocus(fg, "e2"), 1.0 / 6.0))
      assert(approx(edgeFocus(fg, "e3"), 1.0 / 6.0))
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
      assert(approx(nodeFocus(fg, "A"), 1.0 / 16.0))
      assert(approx(nodeFocus(fg, "B"), 1.0 / 16.0))
      assert(approx(edgeFocus(fg, "e3"), 1.0 / 8.0))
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
      assert(approx(nodeFocus(fg, "A"), 1.0 / 6.0))
      assert(approx(edgeFocus(fg, "e1"), 1.0 / 3.0))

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
      val edges = Vector(("eSA", "S", "A", 1.0), ("eAB", "A", "B", 1.0)) ++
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
  }
}
