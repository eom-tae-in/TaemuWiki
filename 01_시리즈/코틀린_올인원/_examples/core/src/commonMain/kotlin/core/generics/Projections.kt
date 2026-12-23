// 노트: 15-04_사용_지점_변성과_스타_프로젝션
package core.generics

// region invariant-copy
fun copyAnimals(from: MutableList<Animal>, to: MutableList<Animal>) {
    for (animal in from) to += animal
}
// endregion

// region out-projection
fun copyFrom(from: MutableList<out Animal>, to: MutableList<Animal>) {
    for (animal in from) to += animal
}

fun copyFromExample(): List<String> {
    val cats = mutableListOf(Cat("나비"), Cat("보리"))
    val everyone = mutableListOf<Animal>(Dog("바둑이"))
    copyFrom(cats, everyone)
    return everyone.map { it.name }
}
// endregion

// region in-projection
fun addCats(to: MutableList<in Cat>) {
    to += Cat("나비")
    val first: Any? = to.first()
    check(first != null)
}

fun addCatsExample(): Pair<Int, Int> {
    val animals = mutableListOf<Animal>(Dog("바둑이"))
    val things = mutableListOf<Any>("상자")
    addCats(animals)
    addCats(things)
    return animals.size to things.size
}
// endregion

// region both
fun <T> move(from: MutableList<out T>, to: MutableList<in T>) {
    to.addAll(from)
    from.clear()
}
// endregion

// region array
fun total(numbers: Array<out Number>): Double = numbers.sumOf { it.toDouble() }

val arrayTotal: Double = total(arrayOf(1, 2, 3))
// endregion

// region star
fun summary(items: MutableList<*>): String {
    val first: Any? = items.firstOrNull()
    return "${items.size}개, 첫째는 $first"
}

fun starExamples(): List<String> =
    listOf(summary(mutableListOf(1, 2)), summary(mutableListOf("가")), summary(mutableListOf<Cat>()))
// endregion

// region star-vs-any
fun clearAll(boxes: List<MutableList<*>>): Int {
    val total = boxes.sumOf { it.size }
    boxes.forEach { it.clear() }
    return total
}
// endregion
