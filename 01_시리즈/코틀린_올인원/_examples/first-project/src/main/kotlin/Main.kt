// region main
fun greeting(name: String): String = "안녕, $name!"

fun main(args: Array<String>) {
    val name = args.firstOrNull() ?: "코틀린"
    println(greeting(name))
}
// endregion
