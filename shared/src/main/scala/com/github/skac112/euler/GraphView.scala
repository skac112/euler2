package com.github.skac112.euler

import cats._
import cats.implicits._
import scala.collection.generic._

object GraphView {
  val NEIGHBOR_SIDE_FORWARD = 0
  val NEIGHBOR_SIDE_BACKWARD = 1
  val NEIGHBOR_SIDE_BOTH = 2

  case class NodeInfo[NI, N](id: NI, data: N) extends Equals {
    def canEqual(other: Any) = {
      other.isInstanceOf[NodeInfo[NI, N]]
    }

    override def equals(other: Any) = {
      other match {
        case that: NodeInfo[NI, N] => that.canEqual(NodeInfo.this) && id == that.id && data == that.data
        case _ => false
      }
    }

    override def hashCode() = {
      val prime = 41
      prime * (prime + id.hashCode) + data.hashCode
    }
  }

  case class EdgeInfo[EI, E, NI](id: EI, data: E, srcNode: NI, dstNode: NI) {
    def canEqual(other: Any) = {
      other.isInstanceOf[EdgeInfo[EI, E, NI]]
    }

    override def equals(other: Any) = {
      other match {
        case that: EdgeInfo[EI, E, NI] => that.canEqual(EdgeInfo.this) && id == that.id && data == that.data
        case _ => false
      }
    }

    override def hashCode() = {
      val prime = 41
      prime * (prime + id.hashCode) + data.hashCode
    }
  }

  type NodeDesignator[N, NI] = NI | NodeInfo[NI, N] | Int
  type EdgeDesignator[E, EI, NI] = EI | EdgeInfo[EI, E, NI] | Int
}

trait GraphView[N, E, M[_]] {
  implicit def m: Monad[M]
  import GraphView._
  type NodeId
  type EdgeId
  type ThisNodeDesignator = NodeDesignator[N, NodeId]
  type ThisEdgeDesignator = EdgeDesignator[E, EdgeId, NodeId]
  type ThisNodeInfo = NodeInfo[NodeId, N]
  type ThisEdgeInfo = EdgeInfo[EdgeId, E, NodeId]

  def node(nd: ThisNodeDesignator): M[Option[ThisNodeInfo]] = nd match
//      case ni @ NodeInfo(_, _) => impPure(Some(ni))
      case id: NodeId => nodeById(id)
      case idx: Int => throw Exception("Cannot get node by index in GraphView")

  def edge(ed: ThisEdgeDesignator): M[Option[ThisEdgeInfo]] = ed match
//      case ei @ EdgeInfo(_, _, _, _) => impPure(Some(ei))
      case id: EdgeId => edgeById(id)
      case idx: Int => throw Exception("Cannot get edge by index in GraphView")

  def nodeById(nid: NodeId): M[Option[ThisNodeInfo]]

  def edgeById(eid: EdgeId): M[Option[ThisEdgeInfo]]
  
  /**
   * Set of edges of particular node. Parameter direction enables to select in
   * edges, out edges or both types of edges.
   *
   * @param NodeDes
   * @param Direction
   * @return Set of edges of node.
   */
  def edges(nd: ThisNodeDesignator, direction: Int = NEIGHBOR_SIDE_BOTH): M[Set[ThisEdgeInfo]]

  def inEdges(nd: ThisNodeDesignator): M[Set[ThisEdgeInfo]] = edges(nd, NEIGHBOR_SIDE_BACKWARD)

  def outEdges(nd: ThisNodeDesignator): M[Set[ThisEdgeInfo]] = edges(nd, NEIGHBOR_SIDE_FORWARD)

  private def edgeIsBetween(
                             ed: ThisEdgeDesignator,
                             nd1: ThisNodeDesignator,
                             nd2: ThisNodeDesignator, directed: Boolean): M[Boolean] = for {
    ei_o <- edge(ed)
    snid = ei_o.get.srcNode
    dnid = ei_o.get.dstNode
    nid1_o <- nodeId(nd1)
    nid2_o <- nodeId(nd2)
  } yield snid == nid1_o.get && dnid == nid2_o.get || !directed && snid == nid2_o.get && dnid == nid1_o.get

  def nodeId(nd: ThisNodeDesignator): M[Option[NodeId]] = impPure(unwrappedNodeId(nd))

  protected def unwrappedNodeId(nd: ThisNodeDesignator): Option[NodeId] =
    val id: NodeId = nd match
      case ThisNodeInfo(id: NodeId, _) => id
      case idx: Int => throw Exception("Cannot get node by index in GraphView")
      case id: NodeId => id
    Some(id)

  def edgeId(ed: ThisEdgeDesignator): M[Option[EdgeId]] = impPure(unwrappedEdgeId(ed))

  protected def unwrappedEdgeId(ed: ThisEdgeDesignator): Option[EdgeId] =
    val id: EdgeId = ed match
      case EdgeInfo(id: EdgeId, _, _, _) => id
      case idx: Int => throw Exception("Cannot get edge by index in GraphView")
      case id: EdgeId => id
    Some(id)

  protected def impPure[T](something: T): M[T] = implicitly[Monad[M]].pure(something)
}
