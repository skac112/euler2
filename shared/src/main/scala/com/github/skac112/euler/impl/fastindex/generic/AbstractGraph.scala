package com.github.skac112.euler.impl.fastindex.generic

import cats._
import com.github.skac112.euler.Graph

import scala.language.postfixOps

abstract class AbstractGraph[ND, ED, M[_]] extends Graph[ND, ED, Id] {
  import com.github.skac112.euler.GraphView._
  case class NodeStruct(nodeInfo: ThisNodeInfo, inEdges: Map[EdgeId, ThisEdgeInfo], outEdges: Map[EdgeId, ThisEdgeInfo]) {
  }

  type NodesT <: Seq[NodeStruct]
  protected val Nodes: NodesT

  override def nodeCount = Nodes.size

  override def edgeCount = Nodes map { _.outEdges.size } sum

  override def node(nodeDes: ThisNodeDesignator) = nodeDes match {
    case idx: Int => Some(Nodes(idx).nodeInfo)
    case ni: ThisNodeInfo => Some(ni)
    case n_id: NodeId => Nodes map { _.nodeInfo } find { _.id == n_id }
  }
}
