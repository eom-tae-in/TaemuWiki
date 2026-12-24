package sc

trait Greeter { def name: String; def greet: String = "hi " + name }
case class User(name: String, age: Int) extends Greeter

object Poly {
  def f(x: Int): Int = x * x + 3 * x - 7
  def sum(n: Int): Long = { var s = 0L; var i = 0; while (i < n) { s += f(i % 1000); i += 1 }; s }
  def numbers: List[Int] = List(1, 2, 3)
}
