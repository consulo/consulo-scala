//comment
package A

//comment
import a.b

import b.c
import c.d

class A {
  def foo = 1
  def goo = 2
  type S = String
  val a = 1

  val b = 2
  val c = 2


}

trait B {

  val b = 2
  val c = 2

  def foo
  def goo
  def too = {


    val x = 2
    new J {
      def goo = 1
    }
    def tooInner = 42
  }

  def baz = {
    42
  }
}
