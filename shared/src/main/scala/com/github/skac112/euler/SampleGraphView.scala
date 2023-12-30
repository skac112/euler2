package com.github.skac112.euler

import cats.{Id, Monad}
import com.github.skac112.euler.GraphView.NEIGHBOR_SIDE_BOTH

case class SampleGraphView() extends GraphView[Int, Int, Id] {
  override def m: Monad[Id] = implicitly

  override type NodeId = String
  override type EdgeId = String
//  override type NodeDesignator = NodeInfo|NodeId
//  override type EdgeDesignator = EdgeInfo|EdgeId
  override def edges(nd: NodeDesignator, direction: Int = NEIGHBOR_SIDE_BOTH): Set[EdgeInfo] = Set()

//  override def nodeById(id: NodeId): Option[NodeInfo] = None
  override def edgeById(id: EdgeId): Option[EdgeInfo] = None

  override def nodeId(nd: NodeDesignator): Option[NodeId] = nd match {
    case nd: NodeId => Some(nd)
    case _ => node(nd) map { ni_o => ni_o.id }
  }

  override def node(nd: NodeDesignator): Option[NodeInfo] = nd match {
    case nd: NodeId => nodeById(nd)
    case nd: NodeInfo => nodeById(nd.id)
  }
  override def edge(ed: EdgeDesignator): Option[EdgeInfo] = super.edge(ed)

  override def nodeById(id: NodeId): Option[NodeInfo] = id match
    case "example_id" => Some(NodeInfo("example_id", 1))
    case _ => None
}
