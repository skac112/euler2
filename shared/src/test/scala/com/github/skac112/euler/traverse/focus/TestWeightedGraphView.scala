package com.github.skac112.euler.traverse.focus

import cats.{Id, Monad}
import com.github.skac112.euler.GraphView.{Direction, EdgeDesignator, EdgeInfo, NodeDesignator, NodeInfo}
import com.github.skac112.euler.WeightedGraphView

case class TestWeightedGraphView(
  nodeWeights: Map[String, Double],
  edgeData: Vector[(String, String, String, Double)]
) extends WeightedGraphView[String, String, Id] {
  override def m: Monad[Id] = Monad[Id]
  override type NodeId = String
  override type EdgeId = String

  private lazy val nodeInfos: Map[String, ThisNodeInfo] =
    nodeWeights.keys.map(id => id -> NodeInfo[String, String](id, id)).toMap
  private lazy val edgeInfos: Map[String, ThisEdgeInfo] =
    edgeData.map { case (id, src, dst, _) => id -> EdgeInfo[String, String, String](id, id, src, dst) }.toMap
  private lazy val edgeWeights: Map[String, Double] =
    edgeData.map { case (id, _, _, w) => id -> w }.toMap

  override def nodeById(nid: String): Option[ThisNodeInfo] = nodeInfos.get(nid)

  override def edgeById(eid: String): Option[ThisEdgeInfo] = edgeInfos.get(eid)

  override def edges(nd: ThisNodeDesignator, direction: Direction): Set[ThisEdgeInfo] = {
    val idOpt: Option[String] = nd match {
      case id: String => Some(id)
      case ni: NodeInfo[?, ?] => Some(ni.id.asInstanceOf[String])
      case _ => None
    }
    idOpt.map { id =>
      edgeInfos.values.filter { ei =>
        direction match {
          case Direction.FORWARD => ei.srcNode == id
          case Direction.BACKWARD => ei.dstNode == id
          case Direction.BIDIRECT => ei.srcNode == id || ei.dstNode == id
        }
      }.toSet
    }.getOrElse(Set.empty)
  }

  override def getNodeWeight(nodeDes: ThisNodeDesignator): Double = nodeDes match {
    case id: String => nodeWeights.getOrElse(id, 1.0)
    case ni: NodeInfo[?, ?] => nodeWeights.getOrElse(ni.id.asInstanceOf[String], 1.0)
    case _ => 1.0
  }

  override def getEdgeWeight(edgeDes: ThisEdgeDesignator): Double = edgeDes match {
    case id: String => edgeWeights.getOrElse(id, 1.0)
    case ei: EdgeInfo[?, ?, ?] => edgeWeights.getOrElse(ei.id.asInstanceOf[String], 1.0)
    case _ => 1.0
  }
}
