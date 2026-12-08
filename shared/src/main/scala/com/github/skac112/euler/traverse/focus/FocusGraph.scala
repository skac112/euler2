package com.github.skac112.euler.traverse.focus

import cats.Monad
import cats.implicits.*
import com.github.skac112.euler.GraphView.{Direction, EdgeDesignator, EdgeInfo, NodeDesignator, NodeInfo}
import com.github.skac112.euler.{Graph, WeightedGraphView}

import scala.collection.immutable.VectorMap
import scala.collection.mutable

object FocusGraph {
  case class FocusNodeData[N, NI, M[_]](focus: Double, baseNode: NodeDesignator[N, NI], depth: Int)
  case class FocusEdgeData[NI, E, EI, M[_]](focus: Double, baseEdge: EdgeDesignator[E, EI, NI], depth: Int)

  case class TraverseOptions(
    focusDecay: Double,
    layerCutOff: Double,
    focusCutOff: Double,
    direction: Direction = Direction.BIDIRECT)

  val defaultTraverseOptions: TraverseOptions = TraverseOptions(
    focusDecay = 0.5,
    layerCutOff = 0.2,
    focusCutOff = 0.3,
    direction = Direction.BIDIRECT)

  private type RefinedWeightedGraphView[N, NI, E, EI, M[_]] =
    WeightedGraphView[N, E, M] { type NodeId = NI; type EdgeId = EI }

  private case class TraversalNode[NI, N](info: NodeInfo[NI, N], focus: Double, depth: Int)

  private case class TraversalEdge[EI, E, NI](info: EdgeInfo[EI, E, NI], focus: Double, depth: Int)

  private case class TraversalResult[NI, N, EI, E](
    nodes: VectorMap[NI, TraversalNode[NI, N]],
    edges: VectorMap[EI, TraversalEdge[EI, E, NI]])

  private case class TraversalState[NI, N, EI, E](
    nodes: VectorMap[NI, TraversalNode[NI, N]],
    edges: VectorMap[EI, TraversalEdge[EI, E, NI]],
    depth: Map[NI, Int],
    layer: Vector[TraversalNode[NI, N]],
    layerTotal: Double)

  private def validateOptions(options: TraverseOptions): Unit = {
    if (options.focusDecay.isNaN || options.focusDecay < 0.0 || options.focusDecay >= 1.0)
      throw new IllegalArgumentException("focusDecay must be in [0, 1)")
    if (options.layerCutOff.isNaN || options.layerCutOff.isInfinity || options.layerCutOff < 0.0)
      throw new IllegalArgumentException("layerCutOff must be finite and non-negative")
    if (options.focusCutOff.isNaN || options.focusCutOff.isInfinity || options.focusCutOff < 0.0)
      throw new IllegalArgumentException("focusCutOff must be finite and non-negative")
  }

  private def emptyFocusGraph[N, NI, E, EI, M[_]](
    baseGraphView: RefinedWeightedGraphView[N, NI, E, EI, M]
  )(using monad: Monad[M]): FocusGraph[N, NI, E, EI, M] = {
    FocusGraph(
      baseGraphView,
      VectorMap.empty[String, NodeInfo[String, FocusNodeData[N, NI, M]]],
      VectorMap.empty[String, EdgeInfo[String, FocusEdgeData[NI, E, EI, M], String]])
  }

  def traverse[N, NI, E, EI, M[_]](
    baseGraphView: RefinedWeightedGraphView[N, NI, E, EI, M],
    startNode: NodeDesignator[N, NI],
    options: TraverseOptions = defaultTraverseOptions
  )(using monad: Monad[M]): M[FocusGraph[N, NI, E, EI, M]] = {
    validateOptions(options)
    val startInfoM: M[Option[NodeInfo[NI, N]]] = startNode match {
      case ni: NodeInfo[?, ?] => baseGraphView.nodeById(ni.id.asInstanceOf[NI])
      case _ => baseGraphView.node(startNode)
    }
    startInfoM.flatMap {
      case None => monad.pure(emptyFocusGraph(baseGraphView))
      case Some(startInfo) =>
        runTraversal(baseGraphView, startInfo, options).map { result =>
          val (aliveNodes, aliveEdges) = prune(result, startInfo.id, options)
          buildFocusGraph(baseGraphView, result, aliveNodes, aliveEdges, startInfo.id, options)
        }
    }
  }

  private def runTraversal[N, NI, E, EI, M[_]](
    baseGraphView: RefinedWeightedGraphView[N, NI, E, EI, M],
    startInfo: NodeInfo[NI, N],
    options: TraverseOptions
  )(using monad: Monad[M]): M[TraversalResult[NI, N, EI, E]] = {
    val startNode = TraversalNode(startInfo, 1.0, 0)
    val initial = TraversalState(
      VectorMap(startInfo.id -> startNode),
      VectorMap.empty[EI, TraversalEdge[EI, E, NI]],
      Map(startInfo.id -> 0),
      Vector(startNode),
      1.0)
    def loop(state: TraversalState[NI, N, EI, E]): M[TraversalResult[NI, N, EI, E]] = {
      if (state.layer.isEmpty) monad.pure(TraversalResult(state.nodes, state.edges))
      else processLayer(baseGraphView, options, state).flatMap(loop)
    }
    loop(initial)
  }

  private def processLayer[N, NI, E, EI, M[_]](
    baseGraphView: RefinedWeightedGraphView[N, NI, E, EI, M],
    options: TraverseOptions,
    state: TraversalState[NI, N, EI, E]
  )(using monad: Monad[M]): M[TraversalState[NI, N, EI, E]] = {
    val current = state.layer.sortBy(_.info.id.toString)
    val edgesM: M[Vector[(TraversalNode[NI, N], Vector[EdgeInfo[EI, E, NI]])]] =
      current.toVector.traverse { tn =>
        baseGraphView.edges(tn.info, options.direction).map(es => tn -> es.toVector.sortBy(_.id.toString))
      }
    edgesM.flatMap { perNode =>
      val localDepth = mutable.Map.empty[NI, Int]
      localDepth ++= state.depth
      val occurrences = mutable.ArrayBuffer.empty[(EdgeInfo[EI, E, NI], TraversalNode[NI, N], NI, Boolean)]
      val discovered = mutable.LinkedHashSet.empty[NI]
      perNode.foreach { case (tn, es) =>
        val u = tn.info.id
        es.foreach { e =>
          val targets: Vector[NI] = options.direction match {
            case Direction.FORWARD =>
              if (e.srcNode == u) Vector(e.dstNode) else Vector.empty
            case Direction.BACKWARD =>
              if (e.dstNode == u) Vector(e.srcNode) else Vector.empty
            case Direction.BIDIRECT =>
              if (e.srcNode == u && e.dstNode == u) Vector(u)
              else if (e.srcNode == u) Vector(e.dstNode)
              else if (e.dstNode == u) Vector(e.srcNode)
              else Vector.empty
          }
          targets.distinct.foreach { v =>
            localDepth.get(v) match {
              case Some(vd) if vd < tn.depth => ()
              case Some(vd) if vd == tn.depth =>
                occurrences += ((e, tn, v, true))
              case Some(vd) if vd == tn.depth + 1 =>
                occurrences += ((e, tn, v, false))
              case Some(_) => ()
              case None =>
                localDepth(v) = tn.depth + 1
                discovered += v
                occurrences += ((e, tn, v, false))
            }
          }
        }
      }
      val edgeInfoById: Map[EI, EdgeInfo[EI, E, NI]] = occurrences.map(o => o._1.id -> o._1).toMap
      val edgeIds = edgeInfoById.keys.toVector.sortBy(_.toString)
      val discoveredIds = discovered.toVector
      val dataM: M[(Map[EI, Double], Map[NI, NodeInfo[NI, N]], Map[NI, Double])] = for {
        edgeWeights <- edgeIds.traverse(eid => baseGraphView.getEdgeWeight(edgeInfoById(eid)).map(eid -> _)).map(_.toMap)
        infos <- discoveredIds.traverse(id => baseGraphView.nodeById(id).map(opt => id -> opt)).map(_.collect {
          case (id, Some(ni)) => (id, ni)
        })
        nodeWeights <- infos.traverse { case (id, ni) => baseGraphView.getNodeWeight(ni).map(id -> _) }.map(_.toMap)
      } yield (edgeWeights, infos.toMap, nodeWeights)
      dataM.map { case (edgeWeights, infoMap, nodeWeights) =>
        finishLayer(state, current, occurrences.toVector, discoveredIds, edgeInfoById, edgeWeights, infoMap, nodeWeights, options)
      }
    }
  }

  private def finishLayer[NI, N, E, EI](
    state: TraversalState[NI, N, EI, E],
    current: Vector[TraversalNode[NI, N]],
    occurrences: Vector[(EdgeInfo[EI, E, NI], TraversalNode[NI, N], NI, Boolean)],
    discoveredIds: Vector[NI],
    edgeInfoById: Map[EI, EdgeInfo[EI, E, NI]],
    edgeWeights: Map[EI, Double],
    infoMap: Map[NI, NodeInfo[NI, N]],
    nodeWeights: Map[NI, Double],
    options: TraverseOptions): TraversalState[NI, N, EI, E] = {
    val d = current.head.depth
    val validOccurrences = occurrences.filter(o => state.nodes.contains(o._3) || infoMap.contains(o._3))
    val prelimEdges = mutable.LinkedHashMap.empty[EI, Double]
    val edgeSameLayer = mutable.Map.empty[EI, Boolean]
    val edgeTargetNext = mutable.Map.empty[EI, NI]
    validOccurrences.foreach { case (e, src, tgt, same) =>
      edgeSameLayer(e.id) = same
      if (!same) edgeTargetNext(e.id) = tgt
      prelimEdges.update(e.id, prelimEdges.getOrElse(e.id, 0.0) + edgeWeights.getOrElse(e.id, 0.0) * src.focus)
    }
    val prelimNodeSum = mutable.Map.empty[NI, Double].withDefaultValue(0.0)
    prelimEdges.foreach { case (eid, p) =>
      if (!edgeSameLayer.getOrElse(eid, false)) {
        edgeTargetNext.get(eid).foreach(v => prelimNodeSum(v) = prelimNodeSum(v) + p)
      }
    }
    val prelimNode = prelimNodeSum.map { case (id, s) => id -> s * nodeWeights.getOrElse(id, 0.0) }.toMap

    val Td = state.layerTotal
    val Tnext = Td * (1.0 - options.focusDecay)
    val edgeSum = prelimEdges.values.sum
    val normEdges: Map[EI, Double] =
      if (edgeSum > 0.0) prelimEdges.view.mapValues(p => p * Td / edgeSum).toMap
      else prelimEdges.keys.map(_ -> 0.0).toMap
    val nodeSum = prelimNode.values.sum
    val normNodes: Map[NI, Double] =
      if (nodeSum > 0.0) prelimNode.view.mapValues(p => p * Tnext / nodeSum).toMap
      else prelimNode.keys.map(_ -> 0.0).toMap

    val keptNodeIds = discoveredIds.filter(id => normNodes.getOrElse(id, 0.0) >= options.layerCutOff)
    val keptNodeSum = keptNodeIds.map(id => normNodes.getOrElse(id, 0.0)).sum
    val finalNodeFocus: Map[NI, Double] =
      if (keptNodeSum > 0.0) keptNodeIds.map(id => id -> normNodes.getOrElse(id, 0.0) * Tnext / keptNodeSum).toMap
      else keptNodeIds.map(_ -> 0.0).toMap

    val keptNext = keptNodeIds.toSet
    val crossCount = mutable.Map.empty[NI, Int].withDefaultValue(0)
    prelimEdges.keys.foreach { eid =>
      if (!edgeSameLayer.getOrElse(eid, false)) {
        edgeTargetNext.get(eid).filter(keptNext.contains).foreach(v => crossCount(v) = crossCount(v) + 1)
      }
    }
    val sortedEdgeIds = prelimEdges.keys.toVector.sortBy(eid => (normEdges.getOrElse(eid, 0.0), eid.toString))
    val keptEdgeIds = mutable.LinkedHashSet.empty[EI]
    sortedEdgeIds.foreach { eid =>
      val f = normEdges.getOrElse(eid, 0.0)
      if (edgeSameLayer.getOrElse(eid, false)) {
        if (f >= options.layerCutOff) keptEdgeIds += eid
      } else {
        edgeTargetNext.get(eid) match {
          case Some(v) if keptNext.contains(v) =>
            if (f >= options.layerCutOff) keptEdgeIds += eid
            else if (crossCount(v) > 1) crossCount(v) = crossCount(v) - 1
            else keptEdgeIds += eid
          case _ => ()
        }
      }
    }
    val keptEdgeSum = keptEdgeIds.toVector.map(eid => normEdges.getOrElse(eid, 0.0)).sum
    val finalEdgeFocus: Map[EI, Double] =
      if (keptEdgeSum > 0.0) keptEdgeIds.toVector.map(eid => eid -> normEdges.getOrElse(eid, 0.0) * Td / keptEdgeSum).toMap
      else keptEdgeIds.toVector.map(_ -> 0.0).toMap

    val nextLayerNodes = keptNodeIds.sortBy(_.toString).map { id =>
      TraversalNode(infoMap(id), finalNodeFocus.getOrElse(id, 0.0), d + 1)
    }
    val keptEdges = keptEdgeIds.toVector.sortBy(_.toString).map { eid =>
      eid -> TraversalEdge(edgeInfoById(eid), finalEdgeFocus.getOrElse(eid, 0.0), d)
    }
    TraversalState(
      state.nodes ++ nextLayerNodes.map(tn => tn.info.id -> tn),
      state.edges ++ keptEdges,
      state.depth ++ nextLayerNodes.map(tn => tn.info.id -> tn.depth),
      nextLayerNodes,
      Tnext)
  }

  private def prune[NI, N, E, EI](
    result: TraversalResult[NI, N, EI, E],
    startId: NI,
    options: TraverseOptions): (mutable.Set[NI], mutable.Set[EI]) = {
    val nodes = result.nodes
    val edges = result.edges
    val depth: Map[NI, Int] = nodes.map { case (id, tn) => id -> tn.depth }.toMap
    val aliveNodes = mutable.Set.from(nodes.keys)
    val aliveEdges = mutable.Set.from(edges.keys)
    val maxDepth = if (nodes.isEmpty) 0 else nodes.values.map(_.depth).max

    final case class Arc(e: EI, other: NI)
    final case class PathStructure(
      nodeSet: Set[NI],
      edgeSet: Set[EI],
      nodesByDepth: Map[Int, Set[NI]],
      edgesByDepth: Map[Int, Set[EI]])

    val out = mutable.Map.empty[NI, mutable.ArrayBuffer[Arc]]
    val in = mutable.Map.empty[NI, mutable.ArrayBuffer[Arc]]
    val incident = mutable.Map.empty[NI, mutable.ArrayBuffer[EI]]

    def addIncident(n: NI, e: EI): Unit =
      incident.getOrElseUpdate(n, mutable.ArrayBuffer.empty) += e

    def addArc(from: NI, to: NI, eid: EI): Unit = {
      if (from != to) {
        val du = depth(from)
        val dv = depth(to)
        if (dv == du || dv == du + 1) {
          out.getOrElseUpdate(from, mutable.ArrayBuffer.empty) += Arc(eid, to)
          in.getOrElseUpdate(to, mutable.ArrayBuffer.empty) += Arc(eid, from)
        }
      }
    }

    edges.foreach { case (eid, te) =>
      val u = te.info.srcNode
      val v = te.info.dstNode
      addIncident(u, eid)
      addIncident(v, eid)
      options.direction match {
        case Direction.FORWARD => addArc(u, v, eid)
        case Direction.BACKWARD => addArc(v, u, eid)
        case Direction.BIDIRECT =>
          addArc(u, v, eid)
          addArc(v, u, eid)
      }
    }

    val edgeArcs: Map[EI, Vector[(NI, NI)]] = edges.map { case (eid, te) =>
      val arcs = mutable.ArrayBuffer.empty[(NI, NI)]
      def consider(from: NI, to: NI): Unit = {
        if (from != to) {
          val du = depth(from)
          val dv = depth(to)
          if (dv == du || dv == du + 1) arcs += ((from, to))
        }
      }
      options.direction match {
        case Direction.FORWARD => consider(te.info.srcNode, te.info.dstNode)
        case Direction.BACKWARD => consider(te.info.dstNode, te.info.srcNode)
        case Direction.BIDIRECT =>
          consider(te.info.srcNode, te.info.dstNode)
          consider(te.info.dstNode, te.info.srcNode)
      }
      eid -> arcs.toVector
    }.toMap

    val structures = mutable.Map.empty[NI, PathStructure]
    val nodeDependents = mutable.Map.empty[NI, mutable.Set[NI]]
    val edgeDependents = mutable.Map.empty[EI, mutable.Set[NI]]

    def groupNodes(ns: Set[NI]): Map[Int, Set[NI]] =
      ns.groupBy(depth).view.mapValues(_.toSet).toMap

    def groupEdges(es: Set[EI]): Map[Int, Set[EI]] =
      es.groupBy(e => edges(e).depth).view.mapValues(_.toSet).toMap

    def register(w: NI, ps: PathStructure): Unit = {
      structures(w) = ps
      ps.nodeSet.foreach(n => nodeDependents.getOrElseUpdate(n, mutable.Set.empty) += w)
      ps.edgeSet.foreach(e => edgeDependents.getOrElseUpdate(e, mutable.Set.empty) += w)
    }

    def unregister(w: NI): Unit = {
      structures.remove(w).foreach { ps =>
        ps.nodeSet.foreach(n => nodeDependents.get(n).foreach(_.remove(w)))
        ps.edgeSet.foreach(e => edgeDependents.get(e).foreach(_.remove(w)))
      }
    }

    def buildStructure(w: NI): PathStructure = {
      val wDepth = depth(w)
      val visited = mutable.Set.empty[NI]
      val collectedEdges = mutable.Set.empty[EI]
      val queue = mutable.Queue.empty[NI]
      visited += w
      queue.enqueue(w)
      while (queue.nonEmpty) {
        val x = queue.dequeue()
        in.getOrElse(x, mutable.ArrayBuffer.empty).foreach { arc =>
          if (aliveEdges(arc.e) && aliveNodes(arc.other) && depth(arc.other) <= wDepth) {
            collectedEdges += arc.e
            if (!visited(arc.other)) {
              visited += arc.other
              queue.enqueue(arc.other)
            }
          }
        }
      }
      val ns = visited.toSet
      val es = collectedEdges.toSet
      PathStructure(ns, es, groupNodes(ns), groupEdges(es))
    }

    def recompute(w: NI, old: PathStructure, excludedNode: Option[NI], excludedEdges: Set[EI]): Option[PathStructure] = {
      def allowedNode(n: NI): Boolean = old.nodeSet.contains(n) && aliveNodes(n) && !excludedNode.contains(n)
      def allowedEdge(e: EI): Boolean = old.edgeSet.contains(e) && aliveEdges(e) && !excludedEdges.contains(e)

      val forward = mutable.Set.empty[NI]
      val fq = mutable.Queue.empty[NI]
      if (old.nodeSet.contains(startId) && allowedNode(startId)) {
        forward += startId
        fq.enqueue(startId)
      }
      while (fq.nonEmpty) {
        val x = fq.dequeue()
        out.getOrElse(x, mutable.ArrayBuffer.empty).foreach { arc =>
          if (allowedEdge(arc.e) && allowedNode(arc.other) && !forward(arc.other)) {
            forward += arc.other
            fq.enqueue(arc.other)
          }
        }
      }
      if (!forward.contains(w)) None
      else {
        val backward = mutable.Set.empty[NI]
        val bq = mutable.Queue.empty[NI]
        if (allowedNode(w)) {
          backward += w
          bq.enqueue(w)
        }
        while (bq.nonEmpty) {
          val x = bq.dequeue()
          in.getOrElse(x, mutable.ArrayBuffer.empty).foreach { arc =>
            if (allowedEdge(arc.e) && allowedNode(arc.other) && !backward(arc.other)) {
              backward += arc.other
              bq.enqueue(arc.other)
            }
          }
        }
        val onPath = forward.intersect(backward)
        if (!onPath.contains(startId)) None
        else {
          val newEdges = mutable.Set.empty[EI]
          old.edgeSet.foreach { e =>
            if (allowedEdge(e) && edgeArcs.getOrElse(e, Vector.empty).exists { case (u, v) => onPath.contains(u) && onPath.contains(v) }) {
              newEdges += e
            }
          }
          val ns = onPath.toSet
          val es = newEdges.toSet
          Some(PathStructure(ns, es, groupNodes(ns), groupEdges(es)))
        }
      }
    }

    val blockedByNode = mutable.Map.empty[NI, mutable.Set[NI]]
    val blockersOf = mutable.Map.empty[NI, mutable.Set[NI]]

    def clearBlocked(cand: NI): Unit = {
      blockersOf.remove(cand).foreach { bs =>
        bs.foreach(b => blockedByNode.get(b).foreach(_.remove(cand)))
      }
    }

    def recordBlocked(cand: NI, blockers: Set[NI]): Unit = {
      clearBlocked(cand)
      if (blockers.nonEmpty) {
        blockersOf(cand) = mutable.Set.from(blockers)
        blockers.foreach(b => blockedByNode.getOrElseUpdate(b, mutable.Set.empty) += cand)
      }
    }

    def unblockedByRemoval(v: NI): Vector[NI] = {
      val candidates = blockedByNode.remove(v).map(_.toVector).getOrElse(Vector.empty)
      val unblocked = mutable.ArrayBuffer.empty[NI]
      candidates.foreach { c =>
        blockersOf.get(c).foreach { bs =>
          bs -= v
          if (bs.isEmpty) {
            blockersOf.remove(c)
            unblocked += c
          }
        }
      }
      unblocked.toVector
    }

    def aliveIncident(v: NI): Set[EI] =
      incident.getOrElse(v, mutable.ArrayBuffer.empty).filter(aliveEdges).toSet

    def evaluateNode(v: NI): Either[Set[NI], List[(NI, PathStructure)]] = {
      val affected = nodeDependents.get(v).map(_.toSet - v).getOrElse(Set.empty)
      val incidentSet = aliveIncident(v)
      val updates = mutable.ListBuffer.empty[(NI, PathStructure)]
      val blockers = mutable.Set.empty[NI]
      affected.foreach { w =>
        structures.get(w) match {
          case Some(old) =>
            recompute(w, old, Some(v), incidentSet) match {
              case Some(nps) => updates += (w -> nps)
              case None => blockers += w
            }
          case None => ()
        }
      }
      if (blockers.nonEmpty) Left(blockers.toSet) else Right(updates.toList)
    }

    def commitNodeRemoval(v: NI, updates: List[(NI, PathStructure)]): Unit = {
      val incidentSet = aliveIncident(v)
      unregister(v)
      updates.foreach { case (w, nps) =>
        unregister(w)
        register(w, nps)
      }
      aliveNodes -= v
      incidentSet.foreach { e =>
        aliveEdges -= e
        edgeDependents.remove(e)
      }
      nodeDependents.remove(v)
    }

    def ensureLayerStructures(d: Int): Unit = {
      aliveNodes.filter(id => depth(id) == d && !structures.contains(id)).toVector.sortBy(_.toString).foreach { id =>
        register(id, buildStructure(id))
      }
    }

    def removeDeepestLowFocus(): Unit = {
      val toRemove = aliveNodes.filter(id => id != startId && depth(id) == maxDepth && nodes(id).focus < options.focusCutOff).toVector
      toRemove.foreach { v =>
        val incidentSet = aliveIncident(v)
        unregister(v)
        aliveNodes -= v
        incidentSet.foreach { e =>
          aliveEdges -= e
          edgeDependents.remove(e)
        }
        nodeDependents.remove(v)
      }
    }

    def processLayerNodes(d: Int): Unit = {
      if (d > 0) {
        val ordering: Ordering[NI] = (a, b) => {
          val byFocus = java.lang.Double.compare(nodes(a).focus, nodes(b).focus)
          if (byFocus != 0) -byFocus
          else -a.toString.compareTo(b.toString)
        }
        val work = mutable.PriorityQueue.empty[NI](ordering)
        val queued = mutable.Set.empty[NI]
        def enqueue(id: NI): Unit = {
          if (aliveNodes(id) && id != startId && nodes(id).focus < options.focusCutOff && !queued(id)) {
            queued += id
            work.enqueue(id)
          }
        }
        aliveNodes.filter(id => depth(id) == d && id != startId && nodes(id).focus < options.focusCutOff).foreach(enqueue)
        while (work.nonEmpty) {
          val v = work.dequeue()
          queued -= v
          if (aliveNodes(v) && nodes(v).focus < options.focusCutOff) {
            val incidentSet = aliveIncident(v)
            val sameLayerNeighbors = incidentSet.flatMap { e =>
              if (edges(e).depth == d) {
                val te = edges(e)
                Vector(te.info.srcNode, te.info.dstNode).filter(_ != v)
              } else Vector.empty
            }.filter(n => aliveNodes(n) && depth(n) == d).toVector
            evaluateNode(v) match {
              case Left(blockers) => recordBlocked(v, blockers)
              case Right(updates) =>
                clearBlocked(v)
                commitNodeRemoval(v, updates)
                sameLayerNeighbors.foreach(enqueue)
                unblockedByRemoval(v).foreach(enqueue)
            }
          }
        }
      }
    }

    def processLayerEdges(d: Int): Unit = {
      val candidates = aliveEdges.filter(e => edges(e).depth == d && edges(e).focus < options.focusCutOff).toVector
        .sortBy(e => (edges(e).focus, e.toString))
      candidates.foreach { e =>
        if (aliveEdges(e)) {
          val affected = edgeDependents.get(e).map(_.toSet).getOrElse(Set.empty)
          val updates = mutable.ListBuffer.empty[(NI, PathStructure)]
          var ok = true
          affected.foreach { w =>
            if (ok) {
              structures.get(w) match {
                case Some(old) =>
                  recompute(w, old, None, Set(e)) match {
                    case Some(nps) => updates += (w -> nps)
                    case None => ok = false
                  }
                case None => ()
              }
            }
          }
          if (ok) {
            updates.foreach { case (w, nps) =>
              unregister(w)
              register(w, nps)
            }
            aliveEdges -= e
            edgeDependents.remove(e)
          }
        }
      }
    }

    for (d <- maxDepth to 0 by -1) {
      if (d == maxDepth) removeDeepestLowFocus()
      ensureLayerStructures(d)
      if (d > 0) processLayerNodes(d)
      processLayerEdges(d)
    }
    (aliveNodes, aliveEdges)
  }

  private def buildFocusGraph[N, NI, E, EI, M[_]](
    baseGraphView: RefinedWeightedGraphView[N, NI, E, EI, M],
    result: TraversalResult[NI, N, EI, E],
    aliveNodes: mutable.Set[NI],
    aliveEdges: mutable.Set[EI],
    startId: NI,
    options: TraverseOptions
  )(using monad: Monad[M]): FocusGraph[N, NI, E, EI, M] = {
    val maxDepth = if (aliveNodes.isEmpty) 0 else aliveNodes.map(id => result.nodes(id).depth).max
    val decay = 1.0 - options.focusDecay
    var layerFocus = 1.0
    var globalTotal = 0.0
    var d = 1
    while (d <= maxDepth) {
      layerFocus *= decay
      globalTotal += layerFocus
      d += 1
    }
    val currentTotal =
      aliveNodes.toVector.filter(_ != startId).map(id => result.nodes(id).focus).sum +
        aliveEdges.toVector.map(e => result.edges(e).focus).sum
    val scale = if (currentTotal > 0.0) globalTotal / currentTotal else 1.0

    def nodeFocus(id: NI): Double = if (id == startId) 1.0 else result.nodes(id).focus * scale
    def edgeFocus(id: EI): Double = result.edges(id).focus * scale

    val aliveNodeIds = aliveNodes.toVector.sortBy(_.toString)
    val usedNodeIds = mutable.Set.empty[String]
    def uniqueNodeId(base: String): String = {
      var candidate = base
      var i = 1
      while (usedNodeIds.contains(candidate)) {
        candidate = s"$base#$i"
        i += 1
      }
      usedNodeIds += candidate
      candidate
    }
    val nodeIdMap: Map[NI, String] = aliveNodeIds.map { id =>
      id -> uniqueNodeId(id.toString)
    }.toMap
    val nodeInfos = aliveNodeIds.map { id =>
      val tn = result.nodes(id)
      val data = FocusNodeData[N, NI, M](nodeFocus(id), tn.info, tn.depth)
      nodeIdMap(id) -> NodeInfo[String, FocusNodeData[N, NI, M]](nodeIdMap(id), data)
    }

    val aliveEdgeIds = aliveEdges.toVector.sortBy(_.toString)
    val usedEdgeIds = mutable.Set.empty[String]
    def uniqueEdgeId(base: String): String = {
      var candidate = base
      var i = 1
      while (usedEdgeIds.contains(candidate)) {
        candidate = s"$base#$i"
        i += 1
      }
      usedEdgeIds += candidate
      candidate
    }
    val edgeInfos = aliveEdgeIds.flatMap { id =>
      val te = result.edges(id)
      for {
        src <- nodeIdMap.get(te.info.srcNode)
        dst <- nodeIdMap.get(te.info.dstNode)
      } yield {
        val eid = uniqueEdgeId(id.toString)
        val data = FocusEdgeData[NI, E, EI, M](edgeFocus(id), te.info, te.depth)
        eid -> EdgeInfo[String, FocusEdgeData[NI, E, EI, M], String](eid, data, src, dst)
      }
    }
    FocusGraph(baseGraphView, VectorMap.from(nodeInfos), VectorMap.from(edgeInfos))
  }
}

import FocusGraph.*

case class FocusGraph[N, NI, E, EI, M[_]](
  baseGraphView: WeightedGraphView[N, E, M] {
    type NodeId = NI
    type EdgeId = EI
  },
  nodes: VectorMap[String, NodeInfo[String, FocusNodeData[N, NI, M]]],
  edges: VectorMap[String, EdgeInfo[String, FocusEdgeData[NI, E, EI, M], String]]
)(using val monad: Monad[M])
  extends Graph[FocusNodeData[N, NI, M], FocusEdgeData[NI, E, EI, M], M]
  with WeightedGraphView[FocusNodeData[N, NI, M], FocusEdgeData[NI, E, EI, M], M] {
  import FocusGraph.*

  type NodeId = String
  type EdgeId = String
  type ThisNodeData = FocusNodeData[N, NI, M]
  type ThisEdgeData = FocusEdgeData[NI, E, EI, M]
  override val m: Monad[M] = monad

  private lazy val nodesSeq: Seq[ThisNodeInfo] = nodes.values.toSeq
  private lazy val edgesSeq: Seq[ThisEdgeInfo] = edges.values.toSeq

  override def nodeCount: M[Int] = m.pure(nodes.size)

  override def edgeCount: M[Int] = m.pure(edges.size)

  override def nodeById(nid: String): M[Option[ThisNodeInfo]] = m.pure(nodes.get(nid))

  override def edgeById(eid: String): M[Option[ThisEdgeInfo]] = m.pure(edges.get(eid))

  private def resolveNodeId(nd: ThisNodeDesignator): Option[String] = nd match {
    case id: String => Some(id)
    case ni: NodeInfo[?, ?] => Some(ni.id.asInstanceOf[String])
    case fd: FocusNodeData[?, ?, ?] => nodesSeq.find(_.data == fd.asInstanceOf[ThisNodeData]).map(_.id)
    case idx: Int => nodesSeq.lift(idx).map(_.id)
    case f: Function1[?, ?] =>
      val pred = f.asInstanceOf[ThisNodeInfo => Boolean]
      nodesSeq.find(pred).map(_.id)
    case null => None
  }

  private def resolveEdgeId(ed: ThisEdgeDesignator): Option[String] = ed match {
    case id: String => Some(id)
    case ei: EdgeInfo[?, ?, ?] => Some(ei.id.asInstanceOf[String])
    case fed: FocusEdgeData[?, ?, ?, ?] => edgesSeq.find(_.data == fed.asInstanceOf[ThisEdgeData]).map(_.id)
    case idx: Int => edgesSeq.lift(idx).map(_.id)
    case f: Function1[?, ?] =>
      val pred = f.asInstanceOf[ThisEdgeInfo => Boolean]
      edgesSeq.find(pred).map(_.id)
    case null => None
  }

  override def node(nd: ThisNodeDesignator): M[Option[ThisNodeInfo]] =
    resolveNodeId(nd) match {
      case Some(id) => nodeById(id)
      case None => m.pure(None)
    }

  override def edge(ed: ThisEdgeDesignator): M[Option[ThisEdgeInfo]] =
    resolveEdgeId(ed) match {
      case Some(id) => edgeById(id)
      case None => m.pure(None)
    }

  override def nodes(using ev: Int <:< ThisNodeDesignator): M[Iterable[ThisNodeInfo]] = m.pure(nodesSeq)

  override def edges(using ev: Int <:< ThisEdgeDesignator): M[Iterable[ThisEdgeInfo]] = m.pure(edgesSeq)

  override def edges(nd: ThisNodeDesignator, direction: Direction): M[Set[ThisEdgeInfo]] =
    resolveNodeId(nd) match {
      case Some(id) =>
        val result = edgesSeq.filter { ei =>
          direction match {
            case Direction.FORWARD => ei.srcNode == id
            case Direction.BACKWARD => ei.dstNode == id
            case Direction.BIDIRECT => ei.srcNode == id || ei.dstNode == id
          }
        }.toSet
        m.pure(result)
      case None => m.pure(Set.empty[ThisEdgeInfo])
    }

  override def getNodeWeight(nodeDes: NodeDesignator[ThisNodeData, String]): M[Double] =
    resolveNodeId(nodeDes) match {
      case Some(id) => m.pure(nodes.get(id).map(_.data.focus).getOrElse(0.0))
      case None => m.pure(0.0)
    }

  override def getEdgeWeight(edgeDes: EdgeDesignator[ThisEdgeData, String, String]): M[Double] =
    resolveEdgeId(edgeDes) match {
      case Some(id) => m.pure(edges.get(id).map(_.data.focus).getOrElse(0.0))
      case None => m.pure(0.0)
    }
}
