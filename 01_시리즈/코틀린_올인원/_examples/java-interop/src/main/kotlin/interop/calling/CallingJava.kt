// 노트: 40-04_코틀린에서_자바_호출하기
package interop.calling

import interop.library.BookStore
import interop.library.Member
import interop.library.Shelf
import java.io.IOException

// region properties
fun renameAndRest(member: Member): String {
    member.name = "하늘"           // setName("하늘")
    member.isActive = false        // setActive(false)
    return "${member.name}, ${member.isActive}"
}
// endregion

// region platform
fun nicknameLength(member: Member): Int {
    val nickname = member.findNickname()     // 타입은 String!
    return nickname.length                   // 컴파일러가 막지 않는다
}

fun nicknameOrName(member: Member): String {
    val nickname: String? = member.findNickname()
    return nickname ?: member.name
}
// endregion

// region jspecify
fun memoLength(store: BookStore): Int = store.memo()?.length ?: 0
// endregion

// region shapes
fun fillShelf(shelf: Shelf, titles: Array<String>): List<String> {
    val seen = mutableListOf<String>()
    shelf.putAll(*titles)                          // 자바의 String...
    shelf.onAdded { seen += it }       // 메서드 하나짜리 인터페이스에 람다
    if (shelf.`in`("코틀린")) seen += shelf[0]      // 키워드와 같은 이름, get(int)
    return seen
}
// endregion

// region collections
fun titlesOf(shelf: Shelf): List<String> = shelf.titles          // 읽기 전용으로 받는다
fun addDirectly(shelf: Shelf) { shelf.titles.add("몰래 넣은 책") }   // 그대로 바꿀 수도 있다
fun safeCopy(shelf: Shelf): List<String> = shelf.titles.toList()
// endregion

// region checked
fun loadOrEmpty(path: String): String =
    try { Shelf.load(path) } catch (_: IOException) { "" }
// endregion
