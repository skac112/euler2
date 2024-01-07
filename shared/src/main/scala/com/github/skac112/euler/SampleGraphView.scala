package com.github.skac112.euler

import cats.{Id, Monad}
import com.github.skac112.euler.GraphView.NEIGHBOR_SIDE_BOTH

case class SampleGraphView() extends GraphView[Int, Int, Id] {
  import GraphView._
  override def m: Monad[Id] = implicitly

  override type NodeId = String
  override type EdgeId = String
//  override type NodeDesignator = NodeInfo|NodeId
//  override type EdgeDesignator = EdgeInfo|EdgeId
  override def edges(nd: ThisNodeDesignator, direction: Int = NEIGHBOR_SIDE_BOTH): Set[ThisEdgeInfo] = Set()

//  override def nodeById(id: NodeId): Option[NodeInfo] = None
  override def edgeById(id: EdgeId): Option[ThisEdgeInfo] = None

  override def nodeId(nd: ThisNodeDesignator): Option[NodeId] = nd match {
    case nd: NodeId => Some(nd)
    case _ => node(nd) map { ni_o => ni_o.id }
  }

  override def node(nd: ThisNodeDesignator): Option[ThisNodeInfo] = nd match {
    case nd: NodeId => nodeById(nd)
    case nd: ThisNodeInfo => nodeById(nd.id)
  }
  override def edge(ed: ThisEdgeDesignator): Option[ThisEdgeInfo] = super.edge(ed)

  override def nodeById(id: NodeId): Option[ThisNodeInfo] = id match
    case "example_id" => Some(NodeInfo[NodeId, Int]("example_id", 1))
    case _ => None
}
