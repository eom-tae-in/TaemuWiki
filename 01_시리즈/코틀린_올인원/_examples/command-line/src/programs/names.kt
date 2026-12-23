// region names
fun main(args: Array<String>) {
    val names = args.ifEmpty { arrayOf("코틀린", "자바") }
    for (name in names.sorted()) {
        println("안녕, $name!")
    }
}
// endregion
