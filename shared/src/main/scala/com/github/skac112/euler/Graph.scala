package com.github.skac112.euler

import cats.*
import cats.implicits.*

import scala.language.postfixOps

type GraphAux[N, E, NI, EI, M[_]] = Graph[N, E, M] {
  type NodeId = NI
  type EdgeId = EI
}

/**
 * Graph - a graph view with finite node and edges which can be repeatably enumarated.
 * @tparam N
 * @tparam E
 * @tparam M
 */
trait Graph [N, E, M[_]] extends GraphView[N, E, M] {
  import GraphView._

  def nodeCount: M[Int]

  def edgeCount: M[Int]

  /**
   * Returns all nodes of a graph.
   */
  def nodes(using ev: Int <:< ThisNodeDesignator): M[Iterable[ThisNodeInfo]] = for {
    nodes_m <- nodesM
    nodes_seq <- nodes_m.toSeq.sequence
  } yield nodes_seq

  /**
   * Returns all edges of a graph.
   *
   * @param ev
   * @return
   */
  def edges(using ev: Int <:< ThisEdgeDesignator): M[Iterable[ThisEdgeInfo]] = for {
    edges_m <- edgesM
    edges_seq <- edges_m.toSeq.sequence
  } yield edges_seq

  protected def nodesM(using ev: Int <:< ThisNodeDesignator): M[Iterable[M[ThisNodeInfo]]] = for {
    node_count <- nodeCount
  } yield (0 until node_count).view map {
    node(_) map {
      _.get
    }
  }

  protected def edgesM(using ev: Int <:< ThisEdgeDesignator): M[Iterable[M[ThisEdgeInfo]]] = for {
    edge_count <- edgeCount
  } yield (0 until edge_count).view map {
    edge(_) map {
      _.get
    }
  }

  override def node(nd: ThisNodeDesignator): M[Option[ThisNodeInfo]] = nd match
    case idx: Int => for {
      node_count <- nodeCount
      res <- if (idx >= 0 && idx < node_count) {
        for {
          nodes <- nodes
        } yield Some(nodes.toSeq(idx))
      } else {
        impPure(None)
      }
    } yield res
    case other => super.node(other)

  override def edge(ed: ThisEdgeDesignator): M[Option[ThisEdgeInfo]] = ed match
    case idx: Int => for {
      edge_count <- edgeCount
      res <- if (idx >= 0 && idx < edge_count) {
        for {
          edges <- edges
        } yield Some(edges.toSeq(idx))
      } else {
        impPure(None)
      }
    }  yield res
    case other => super.edge(other)
}
