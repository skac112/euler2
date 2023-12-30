package com.github.skac112.euler

object Main {
  @main def hello() =
    val gv = SampleGraphView()
//    println(gv.nodeId(gv.NodeInfo("example_id", 1)))
    println(gv.node(gv.NodeInfo("example_id_", 2)))
}
