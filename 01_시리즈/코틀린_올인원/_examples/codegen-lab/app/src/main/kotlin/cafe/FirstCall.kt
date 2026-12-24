// 노트: 48-01. 같은 일을 리플렉션으로 할 때와 만들어진 함수로 할 때의 첫 부름과 그다음 부름을 잰다.
package cafe

import kotlin.reflect.full.memberProperties
import kotlin.time.measureTime

// region reflection
fun toMapByReflection(value: Any): Map<String, Any?> =
    value::class.memberProperties.associate { it.name to it.getter.call(value) }
// endregion

private const val REPEAT = 200_000

fun main(arguments: Array<String>) {
    val convert: (Coffee) -> Map<String, Any?> =
        if (arguments.firstOrNull() == "reflection") ::toMapByReflection else { coffee -> coffee.toMap() }
    val coffee = Coffee("라떼", memo = null)
    val first = measureTime { convert(coffee) }
    repeat(REPEAT) { convert(coffee) }
    val later = measureTime { repeat(REPEAT) { convert(coffee) } } / REPEAT
    println("첫 부름 $first, 익숙해진 뒤 한 번에 $later")
}
