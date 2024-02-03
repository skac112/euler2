package com.github.skac112.euler

import cats._
import cats.implicits._
import scala.collection.generic._

object GraphView {
  enum Direction { case FORWARD, BACKWARD, BIDIRECT }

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

  case class Snake[EI, E, NI, N](edge: EdgeInfo[EI, E, NI], node: NodeInfo[NI, N])

  type NodeDesignator[N, NI] = N | NI | NodeInfo[NI, N] | Int | (NodeInfo[NI, N] => Boolean)
  type EdgeDesignator[E, EI, NI] = E | EI | EdgeInfo[EI, E, NI] | Int | (EdgeInfo[EI, E, NI] => Boolean)
}

type GraphViewAux[N, E, NI, EI, M[_]] = GraphView[N, E, M] {
  type NodeId = NI
  type EdgeId = EI
}

trait GraphView[N, E, M[_]] {
  implicit def m: Monad[M]
  import GraphView._
  import GraphView.Direction._
  type NodeId
  type EdgeId
  type ThisNodeDesignator = NodeDesignator[N, NodeId]
  type ThisEdgeDesignator = EdgeDesignator[E, EdgeId, NodeId]
  type ThisNodeInfo = NodeInfo[NodeId, N]
  type ThisEdgeInfo = EdgeInfo[EdgeId, E, NodeId]

  def node(nd: ThisNodeDesignator): M[Option[ThisNodeInfo]] = nd match
      case id: NodeId => nodeById(id)
      case unknown_des @ _  => throw Exception(s"Cannot get node by this designator ($unknown_des)")

  def edge(ed: ThisEdgeDesignator): M[Option[ThisEdgeInfo]] = ed match
      case id: EdgeId => edgeById(id)
      case unknown_des @ _ => throw Exception("Cannot get edge by index in GraphView ($unknown_des)")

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
  def edges(nd: ThisNodeDesignator, direction: Direction): M[Set[ThisEdgeInfo]]

  def inEdges(nd: ThisNodeDesignator): M[Set[ThisEdgeInfo]] = edges(nd, BACKWARD)

  def outEdges(nd: ThisNodeDesignator): M[Set[ThisEdgeInfo]] = edges(nd, FORWARD)

  def snakes(nd: ThisNodeDesignator, direction: Direction = BIDIRECT): M[Set[ThisEdgeInfo]] = ???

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
