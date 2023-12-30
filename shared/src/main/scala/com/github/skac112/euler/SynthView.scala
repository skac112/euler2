package com.github.skac112.euler

import cats.Monad

import scala.Tuple.Union
import scala.Tuple.*

//case class SynthView[NT <: Tuple, ET <: Tuple, NIDT <: Tuple, EIDT <: Tuple, GVT <: Tuple, M[_]: Monad](graphViews: GVT) extends GraphView[NT, ET, NIDT, EIDT, M] {
//  override def m = Monad[M]
//  import GraphView._
//  override def nodeById(id: NIDT) = ???
//
//  override def edgeById(id: EIDT) = ???
//
//  def edges(nd: NodeDesignator, direction: Int = NEIGHBOR_SIDE_BOTH): M[Set[EdgeInfo]] = ???
//}
