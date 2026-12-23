package kt

fun f(x: Int): Int = x * x + 3 * x - 7
fun sum(n: Int): Long { var s = 0L; for (i in 0 until n) s += f(i % 1000); return s }

fun greet(name: String) = "hi $name"
fun greetAll(names: List<String>, prefix: String = "hi") = names.map { "$prefix $it" }

data class User(val name: String, val age: Int)
object Registry { @JvmStatic fun size() = 0; fun name() = "registry" }

suspend fun load(id: Int): User { val a = fetch(id); val b = fetch(id + 1); return User(a + b, id) }
suspend fun fetch(id: Int): String = "u$id"

fun fromJava(map: java.util.Map<String, String>): Int { val v: String = map.get("없는 키"); return v.length }
