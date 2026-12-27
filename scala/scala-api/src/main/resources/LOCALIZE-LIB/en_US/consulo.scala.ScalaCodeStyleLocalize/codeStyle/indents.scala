class A {
  def foo[A](x: Int,
             y: Int): Int = 42

  foo[Int](1, 2)

  def bar(): A = this

  bar()
    .bar()
    .bar()
}
