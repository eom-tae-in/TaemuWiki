// 불변성 전략 (노트 20-04_불변성_전략)
package core.paradigms

// region smallest
data class Profile(val name: String, val city: String, val points: Int)

fun moved(profile: Profile): List<Profile> {
    val after = profile.copy(city = "부산")
    return listOf(profile, after)
}
// endregion

// region shallow
data class LooseTeam(val name: String, val members: MutableList<String>)

fun shallowCopy(): List<Int> {
    val original = LooseTeam("파랑", mutableListOf("다온"))
    val copied = original.copy(name = "빨강")
    copied.members += "가람"
    return listOf(original.members.size, copied.members.size)
}
// endregion

// region nested
data class Address(val city: String, val street: String)

data class Customer(val name: String, val address: Address)

data class Purchase(val id: Int, val customer: Customer)

fun changeStreet(purchase: Purchase, street: String): Purchase = purchase.copy(
    customer = purchase.customer.copy(
        address = purchase.customer.address.copy(street = street),
    ),
)
// endregion

// region defensive
class LeakyPlaylist(val songs: List<String>)

class Playlist(songs: List<String>) {
    private val songs = songs.toMutableList()

    fun add(song: String) {
        songs += song
    }

    fun current(): List<String> = songs.toList()
}

fun leakThroughConstructor(): List<Int> {
    val source = mutableListOf("봄")
    val leaky = LeakyPlaylist(source)
    val safe = Playlist(source)
    source += "여름"
    return listOf(leaky.songs.size, safe.current().size)
}
// endregion

// region structural-sharing
sealed interface Chain<out T> {
    data object End : Chain<Nothing>

    class Link<T>(val value: T, val rest: Chain<T>) : Chain<T>
}

fun <T> Chain<T>.plusFront(value: T): Chain.Link<T> = Chain.Link(value, this)

fun <T> Chain<T>.toList(): List<T> = buildList {
    var current = this@toList
    while (current is Chain.Link) {
        add(current.value)
        current = current.rest
    }
}

fun sharesTail(): Boolean {
    val base = Chain.End.plusFront("나").plusFront("가")
    val left = base.plusFront("왼쪽")
    val right = base.plusFront("오른쪽")
    return left.rest === right.rest
}
// endregion

// region local-mutation
fun evens(limit: Int): List<Int> {
    val found = mutableListOf<Int>()
    var number = 0
    while (number <= limit) {
        found += number
        number += 2
    }
    return found
}
// endregion
