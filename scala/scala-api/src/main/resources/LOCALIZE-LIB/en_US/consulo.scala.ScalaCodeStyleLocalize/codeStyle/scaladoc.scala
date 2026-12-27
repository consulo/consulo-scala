/**
  *   Some description
  *
  * Lists:
  *  1. item 1 line 1
  * item 1 line 2
  * item 1 line 3
  *    I.      item inner 1 line 1
  *            item inner 1 line 2
  *    I. item inner 2 line 1
  *  1. item 2
  *      - item inner 3
  *      - item inner 4 line 1
  * item inner 4 line 2
  *
  *Some other description
  * @note Note that this tag is here just to show
  * how exactly alignment for tags different from parameters and return tags


  * @forExample   Even if the tag is not valid, formatting will still be fine
  *   also, if you choose to preserver spaces in tags, no spaces will be removed after tag value
  * @param x Some parameter named x that has
  * a multiline description
  * @param yy Another parameter named yy
  * @param longParamName Another parameter with a long name
  * @tparam A description of parameter A
  * with very long body
  * @tparam B description of parameter B
  * also with very
  * long body
  * @return Lorem ipsum dolor sit amet, consectetur adipiscing elit, sed do
  *         eiusmod tempor incididunt ut labore et dolore magna aliqua.

  * @throws RuntimeException whenever it feels like it


  * @throws IndexOutOfBoundsException when index is out of bound
  */
def foo[A, B](x: Int, yy: Int, longParamName: Int): Int
