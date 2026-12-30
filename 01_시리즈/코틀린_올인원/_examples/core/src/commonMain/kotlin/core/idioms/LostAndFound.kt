// 노트: 56-01_코틀린_관용구
package core.idioms

// region lost
data class Lost(val item: String, val place: String, val owner: String? = null)
// endregion

// region long
fun noticeLong(items: List<Lost>, place: String): String {
    val found = mutableListOf<String>()
    for (lost in items) {
        if (lost.place == place) {
            var owner = lost.owner
            if (owner == null) {
                owner = "주인 모름"
            }
            found.add(lost.item + "(" + owner + ")")
        }
    }
    if (found.isEmpty()) {
        return "없음"
    }
    return found.joinToString()
}
// endregion

// region idiom
fun notice(items: List<Lost>, place: String): String = items
    .filter { it.place == place }
    .joinToString { "${it.item}(${it.owner ?: "주인 모름"})" }
    .ifEmpty { "없음" }
// endregion

// region let-else
val nicknames = mapOf("하나" to "하나둘", "두리" to null)

fun callByLet(owner: String?): String =
    owner?.let { nicknames[it] } ?: "주인을 몰라요"

fun callByWhen(owner: String?): String = when {
    owner == null -> "주인을 몰라요"
    else -> nicknames[owner] ?: "$owner 님"
}
// endregion

// region too-clever
fun shelfClever(items: List<Lost>): String =
    items.groupBy { it.place }.maxByOrNull { it.value.size }?.let { (place, found) ->
        "$place ${found.size}개".takeIf { found.size > 1 }
    } ?: "비슷비슷해요"
// endregion

// region named
fun shelf(items: List<Lost>): String {
    val countByPlace = items.groupingBy { it.place }.eachCount()
    val busiest = countByPlace.maxByOrNull { it.value } ?: return "비슷비슷해요"
    return if (busiest.value > 1) "${busiest.key} ${busiest.value}개" else "비슷비슷해요"
}
// endregion

// region swap
fun swapped(first: String, second: String): Pair<String, String> {
    var a = first
    var b = second
    a = b.also { b = a }
    return a to b
}
// endregion
