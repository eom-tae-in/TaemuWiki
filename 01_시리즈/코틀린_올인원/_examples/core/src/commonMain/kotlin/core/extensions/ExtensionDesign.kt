// 노트: 16-09_확장_함수_API_설계
package core.extensions

// region member-core
class Playlist(songs: List<String>) {
    private val items = songs.toMutableList()

    val size: Int get() = items.size

    operator fun get(index: Int): String = items[index]

    fun add(song: String) {
        require(song.isNotBlank()) { "제목이 비었어요" }
        items += song
    }
}

fun Playlist.isEmpty(): Boolean = size == 0

fun Playlist.titles(): List<String> = List(size) { this[it] }

fun Playlist.addAll(songs: List<String>) = songs.forEach(::add)
// endregion

// region too-wide
fun String.toOrderCount(): Int = removePrefix("주문 ").removeSuffix("건").toInt()
// endregion

// region narrowed
class OrderLine(private val text: String) {
    fun count(): Int = text.removePrefix("주문 ").removeSuffix("건").toInt()
}
// endregion

// region layer
data class UserRow(val id: Int, val nickname: String?)

data class UserCard(val title: String)

fun UserRow.toCard(): UserCard = UserCard(title = nickname ?: "회원 $id")
// endregion
