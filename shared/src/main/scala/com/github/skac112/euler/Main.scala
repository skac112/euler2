package com.github.skac112.euler

import com.github.skac112.euler.GraphView.NodeDesignator

object Main {

  @main def hello() =
    val gv = SampleGraphView()
    println(gv.node("example_id"))
}
