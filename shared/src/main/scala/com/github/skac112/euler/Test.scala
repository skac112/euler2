package com.github.skac112.euler
import Tuple.*
import scala.util.*

object Test {
  trait FindInTuple[E, T <: Tuple] {
    def find(tup: T): Option[E]
  }

  given findInHead[E, T <: Tuple]: FindInTuple[E, E *: T] with {
    def find(tup: E *: T): Option[E] = Some(tup.head)
  }

  given findInEmpty[E]: FindInTuple[E, EmptyTuple] with {
    def find(tup: EmptyTuple): Option[E] = None
  }

  given findInTail[E, H, T <: Tuple](using findTail: FindInTuple[E, T]): FindInTuple[E, H *: T] with {
    def find(tup: H *: T): Option[E] = findTail.find(tup.tail)
  }

  given FindInTuple[String, Int *: String *: Boolean *: EmptyTuple] with {
    def find(tup: Int *: String *: Boolean *: EmptyTuple): Option[String] = Some(tup._2)
  }

//  given a: Int = 10

  def find[E, T <: Tuple](tup: T)(using finder: FindInTuple[E, T]): Option[E] = {
    finder.find(tup)
  }

  @main
  def main(): Unit = {
//    val tup: Int *: String *: Boolean *: EmptyTuple = 1 *: "abc" *: true *: EmptyTuple
//    println(find[String, Int *: String *: Boolean *: EmptyTuple](tup))
    val gv = SampleGraphView()
    println(gv.nodeId(gv.NodeInfo("example_id", 1)))
  }
}
