// 노트: 23-09_그_밖의_실험_기능
package preview.others

// region local-alias
fun report(): String {
    typealias Stock = Map<String, List<Int>>

    val stock: Stock = mapOf("귤" to listOf(3, 2))
    return stock.entries.joinToString { "${it.key} ${it.value.sum()}" }
}
// endregion

// region const
enum class Level { BASIC }

const val TITLE = "kotlin".uppercase()
const val LIMIT = 10u * 3u
const val LEVEL = Level.BASIC.name
const val TRIMMED = "  귤  ".trim()
// endregion

// region introduced
fun button(
    label: String,
    @IntroducedAt("1.1") color: String = "파랑",
    @IntroducedAt("1.2") width: Int = 100,
): String = "$label $color $width"
// endregion

// region exposed
@OptIn(ExperimentalStdlibApi::class)
@JvmInline
value class Point @JvmExposeBoxed constructor(val value: Int)

@OptIn(ExperimentalStdlibApi::class)
@JvmExposeBoxed
fun save(point: Point): Int = point.value
// endregion

// region reified-catch
inline fun <reified E : Exception> ignoring(block: () -> Unit): Boolean = try {
    block()
    false
} catch (e: E) {
    true
}
// endregion

// region stdlib
@OptIn(ExperimentalStdlibApi::class)
fun member(age: Int): String? = ifOrNull(age >= 20) { "성인 회원" }
// endregion
