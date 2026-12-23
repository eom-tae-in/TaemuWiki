// 노트: 10-08_명세로_보는_타입_시스템(심화)
package core.types

// region intersection
interface Named { val name: String }
interface Priced { val price: Int }

class Snack(override val name: String, override val price: Int) : Named, Priced
class Trip(override val name: String, override val price: Int) : Named, Priced

fun labels(): List<String> = listOf(Snack("과자", 1_500), Trip("제주", 90_000)).map { "${it.name} ${it.price}원" }
// endregion

// region definitely
fun <T> firstOr(values: List<T>, other: T & Any): T & Any = values.firstOrNull() ?: other
// endregion

// region literal
val visits: Long = 1
val level: Byte = 1
val sizes = listOf(1, 2L, 3)
fun hasOne(ids: List<Long>): Boolean = ids.contains(1)
// endregion
