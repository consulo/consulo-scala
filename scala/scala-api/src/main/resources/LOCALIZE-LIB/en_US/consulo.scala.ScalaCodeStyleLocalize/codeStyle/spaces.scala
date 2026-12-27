import scala.collection.immutable.{Seq, List} // one line comment 1

class A {

  def foo(): Int = 42

  // `Within | Simple one line block braces` changes can only be visible if
  // `Wrapping and Braces | Keep when reformatting | Simple blocks/methods in one line` setting is enabled
  def bar(x: Int): Option[Int] = { Some(24) }

  class B() { // one line comment 2
  }

  class C private(val param1: Int, param2: Long) {
  }

  foo[Int]()

  bar(7)

  new B()

  List(1, 2, 3).foreach { item =>
  }

  // `Within | Self type braces` changes can only be visible if
  // `Wrapping and Braces | Class definition | Place self type on new line` setting is disabled
  trait T { self: A =>
  }

  if (true) { // one line comment 3
  }
  else if (false) {
  }
  else {
  }

  for (x <- Option(1); y <- Option(2))
    yield x * y

  for {
    item <- Seq("item1", "item2", "item3")
  } yield item

  while (true) {
  }

  do {
  } while (true)

  try {
  } catch {
  } finally {
  }

  obj.method()
  obj.method("1")
  obj.method("1", "2")
  obj method()
  obj method("1")  // operator-like method call, takes single argument
  obj method("1", "2")
  obj * 42 // operator calls are always surrounded with space
  obj % (42)
  obj + (42, 23)

  "hello" slice(1, 2) intern()

  def +++(s: StringBuilder): StringBuilder = {
    s append (this.toString)
  }

  def fooWithExplicitSpace () {}

  bar(7) match {
    case s@Some(24) =>
    case _ =>
  }

  @inline def multiply(x: Int, y: Int): Int = x * y

  trait X1[F]
  trait X2[F: T]
  trait X4[F: T1 : T2]
  trait X3[F[_] : T]
  trait X5[F[_] : T1 : T2]
  trait X6[F <: G : T1 : T2]
}
