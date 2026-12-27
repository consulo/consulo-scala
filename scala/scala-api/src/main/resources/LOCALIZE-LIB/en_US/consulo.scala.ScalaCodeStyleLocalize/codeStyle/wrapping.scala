private final class A {
  def foo1 = 42

  private final def foo2: Unit = { println(42) }

  def foo3(
    x: Int,
    y: Long,
    str: String
  ) = 42

  def foo4(x: Int,
           y: Long,
           str: String) = 42

  def foo5
  (x: Int, y: Int)
  (u: Int, v: Int) = 42

  class Foo(p1: Int = 0,
            param2: String = "1") {
    def foo(x: Int = 0, y: Int = 1, z: Int = 2) =
      new Foo
  }

  class Foo2(
    p1: Int = 0,
    param2: String = "1"
  ){}

  val x = 42
  val yyy = 23
  val fooObj = new Foo

  fooObj.foo().foo(1, 2).foo(z = 1, y = 2).foo().foo(1, 2, 3).foo()
    .foo().foo()
    .foo(1, 2, 3).foo()

  fooObj.foo().foo(1, 2)

  //Scala 3 syntax
  value.foo1:
    2 + 2
  .foo1:
    2+ 2

  multipleParams(param2 = 4,
                 param3 = 5) {
    println("foo")
  }

  Seq(1, 2).map(x => 42)

  Seq(1, 2).map { x => 42 }

  Seq(1, 2).map(x =>
    42
  )

  Seq(1, 2).map(x => {
    42
  })

  Seq(1, 2).map { x =>
    42
  }

  val b1 = if (true) 1 else 2

  val b2 = if (true)
             1
           else {
           }

  if (true) {
    42
  } else if (false) {
    23
  } else 423

  for (x <- 1 to 5) yield x + 1

  for (x <- 1 to 5;
       y <- 5 to 10) yield x * y

  for {x <- 1 to 5
       y <- 5 to 10} yield x * y

  for (x <- 1 to 5; y <- 5 to 10)
  yield x * y

  for {
    x <- 1 to 5
    y <- 5 to 10
  } yield x * y

  while (true)
    println(42)

  while (true) println(23)

  do println(42) while(true)

  do println(42)
  while(true)

  Some(3) match {
    case Some(a) if a != 2 => println("1")
    case Some(1) |
       Some(2) => println("1 or 2")
    case Some(3) => println("3")

    case _ => println("other")
  }

  try fetchUser() finally println("finally")

  try fetchUser() catch {
    case _: UserNotFoundException =>
      DefaultUser
  } finally {
    println("finally")
  }

  try a + 2
  catch {
    case e => (i: Int) => i + 1
  } finally
    doNothing

  val infixExpr1 = 1 + 2 + (3 + 4) + 5 + 6 +
    7 + 8 + 9 + 10 + 11 + 12 + 13 + (14 +
    15) + 16 + 17 * 18 + 19 + 20

  { println(42) }

//comment at first line
 //comment at second line

  trait A { self: B =>

  }

  val tuple = (1, 2, 3, 4)

  val tupleMultiline = (
    1, 2,
    3, 4
  )

  def foo[
    A, B,
    C <: T[
      D, E,
      F
    ]
  ]: Unit = ???
}

class C1 extends B with T1 with T2 {
}

class C2 extends B with T1 {
}

@Anno1 @Anno2
class Foo3()

@Annotation1 @Annotation2(param1 = "value1", param2 = "value2")
class Foo4(
 @Annotation1 @Annotation2(param1 = "value1", param2 = "value2")
  x: Int,
  @A1 @A2
  y: Int
) {
  @Annotation1 @Annotation2(param1 = "value1", param2 = "value2")
  val field = 42

  @Anno1 @Anno2
  def foo1(): Unit = {
  }

  @Annotation1 @Annotation2(param1 = "value1", param2 = "value2")
  def foo2(): Unit = {
   @Annotation1 @Annotation2(param1 = "value1", param2 = "value2")
   val localVal1: Int = 0
   @A1 @A2
   val localVal2: Int = 0
  }
}

class XmlExamples {
  val books =
    <books>
      <book id="b1615">Don Quixote</book>
      <book id="b1867">War and Peace</book>
    </books>

  tag match {
    case <book id="42">That book</book>  =>
  println ("found!")
    case _ =>
  }
}
