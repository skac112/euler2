package com.github.skac112.euler

trait WeightedGraphView[N, E, M[_]] extends GraphView[N, E, M] {
  def getNodeWeight(nodeDes: ThisNodeDesignator): M[Double]
  def getEdgeWeight(edgeDes: ThisEdgeDesignator): M[Double]
}
