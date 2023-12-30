package com.github.skac112.euler

import cats._
import cats.implicits._
import scala.collection.generic._

object GraphView {
  val NEIGHBOR_SIDE_FORWARD = 0;
  val NEIGHBOR_SIDE_BACKWARD = 1;
  val NEIGHBOR_SIDE_BOTH = 2;
}

trait GraphView[N, E, M[_]] {
  implicit def m: Monad[M]
  import GraphView._
  type NodeDesignator = NodeId | NodeInfo | Int
  type EdgeDesignator = EdgeId | EdgeInfo | Int
  type NodeId
  type EdgeId

  def node(nd: NodeDesignator): M[Option[NodeInfo]] = nd match
      case ni @ NodeInfo(_, _) => impPure(Some(ni))
      case id: NodeId => nodeById(id)
      case idx: Int => throw Exception("Cannot get node by index in GraphView")

  def edge(ed: EdgeDesignator): M[Option[EdgeInfo]] = ed match
      case ei @ EdgeInfo(_, _, _, _) => impPure(Some(ei))
      case id: EdgeId => edgeById(id)
      case idx: Int => throw Exception("Cannot get edge by index in GraphView")

  def nodeById(nid: NodeId): M[Option[NodeInfo]]

  def edgeById(eid: EdgeId): M[Option[EdgeInfo]]

  case class NodeInfo(id: NodeId, data: N) extends Equals {
    def canEqual(other: Any) = {
      other.isInstanceOf[NodeInfo]
    }

    override def equals(other: Any) = {
      other match {
        case that: NodeInfo => that.canEqual(NodeInfo.this) && id == that.id && data == that.data
        case _ => false
      }
    }

    override def hashCode() = {
      val prime = 41
      prime * (prime + id.hashCode) + data.hashCode
    }
  }

  case class EdgeInfo(id: EdgeId, data: E, srcNode: NodeId, dstNode: NodeId) {
    def canEqual(other: Any) = {
      other.isInstanceOf[EdgeInfo]
    }

    override def equals(other: Any) = {
      other match {
        case that: EdgeInfo => that.canEqual(EdgeInfo.this) && id == that.id && data == that.data
        case _ => false
      }
    }

    override def hashCode() = {
      val prime = 41
      prime * (prime + id.hashCode) + data.hashCode
    }
  }

  /**
   * Set of edges of particular node. Parameter direction enables to select in
   * edges, out edges or both types of edges.
   *
   * @param NodeDes
   * @param Direction
   * @return Set of edges of node.
   */
  def edges(nd: NodeDesignator, direction: Int = NEIGHBOR_SIDE_BOTH): M[Set[EdgeInfo]]

  def inEdges(nd: NodeDesignator): M[Set[EdgeInfo]] = edges(nd, NEIGHBOR_SIDE_BACKWARD)

  def outEdges(nd: NodeDesignator): M[Set[EdgeInfo]] = edges(nd, NEIGHBOR_SIDE_FORWARD)

  private def edgeIsBetween(
                             ed: EdgeDesignator,
                             nd1: NodeDesignator,
                             nd2: NodeDesignator, directed: Boolean): M[Boolean] = for {
    ei_o <- edge(ed)
    snid = ei_o.get.srcNode
    dnid = ei_o.get.dstNode
    nid1_o <- nodeId(nd1)
    nid2_o <- nodeId(nd2)
  } yield snid == nid1_o.get && dnid == nid2_o.get || !directed && snid == nid2_o.get && dnid == nid1_o.get

  def nodeId(nd: NodeDesignator): M[Option[NodeId]] = impPure(unwrappedNodeId(nd))

  protected def unwrappedNodeId(nd: NodeDesignator): Option[NodeId] =
    val id: NodeId = nd match
      case NodeInfo(id, _) => id
      case idx: Int => throw Exception("Cannot get node by index in GraphView")
      case id: NodeId => id
    Some(id)

  def edgeId(ed: EdgeDesignator): M[Option[EdgeId]] = impPure(unwrappedEdgeId(ed))

  protected def unwrappedEdgeId(ed: EdgeDesignator): Option[EdgeId] =
    val id: EdgeId = ed match
      case EdgeInfo(id, _, _, _) => id
      case idx: Int => throw Exception("Cannot get edge by index in GraphView")
      case id: EdgeId => id
    Some(id)

  protected def impPure[T](something: T): M[T] = implicitly[Monad[M]].pure(something)
}
