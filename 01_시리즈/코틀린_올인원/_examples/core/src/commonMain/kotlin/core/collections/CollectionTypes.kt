// 컬렉션 계층과 읽기 전용 (노트 18-01_컬렉션_계층과_읽기_전용)
package core.collections

// region smallest
fun total(prices: Collection<Int>): String = "${prices.size}개, 합 ${prices.sum()}"

fun totals(): List<String> = listOf(
    total(listOf(300, 500, 300)),
    total(setOf(300, 500, 300)),
    total(mapOf("빵" to 300, "우유" to 500).values),
)
// endregion

// region view-or-copy
fun viewOrCopy(): Pair<List<String>, List<String>> {
    val source = mutableListOf("가", "나")
    val view: List<String> = source
    val copy: List<String> = source.toList()
    source += "다"
    return view to copy
}
// endregion

// region shallow-copy
class Song(var title: String)

fun shallowCopy(): Pair<String, Int> {
    val songs = mutableListOf(Song("봄"))
    val copy = songs.toList()
    songs[0].title = "여름"
    songs += Song("가을")
    return copy[0].title to copy.size
}
// endregion

// region equality
fun equality(): List<Boolean> = listOf(
    listOf(1, 2) == mutableListOf(1, 2),
    listOf(1, 2) == listOf(2, 1),
    setOf(1, 2) == setOf(2, 1),
)
// endregion

// region playlist
class Playlist {
    private val songs = mutableListOf<String>()

    val live: List<String> get() = songs
    val snapshot: List<String> get() = songs.toList()

    fun add(title: String) {
        songs += title
    }
}
// endregion
