// 노트: 13-06_data_class
package core.classes

// region generated
data class Book(val title: String, val pages: Int)

class PlainBook(val title: String, val pages: Int)

fun generated(): List<Any> {
    val book = Book("코틀린", 300)
    val (title, pages) = book                               // component1(), component2()
    return listOf(
        book.toString(),
        book == Book("코틀린", 300),
        PlainBook("코틀린", 300) == PlainBook("코틀린", 300),
        setOf(book, Book("코틀린", 300)).size,
        book.copy(pages = 320),
        "$title $pages",
    )
}
// endregion

// region body-property
data class Photo(val file: String) {
    var likes: Int = 0                                      // 주 생성자 밖이라 비교에 안 들어간다
}

fun bodyProperty(): List<Any> {
    val first = Photo("a.png").apply { likes = 10 }
    val second = Photo("a.png").apply { likes = 99 }
    return listOf(first == second, first.toString(), first.copy().likes)
}
// endregion

// region shallow-copy
data class Team(val name: String, val members: MutableList<String>)

fun shallowCopy(): List<List<String>> {
    val blue = Team("청팀", mutableListOf("다온"))
    val copied = blue.copy(name = "홍팀")
    copied.members += "하람"                                 // 같은 목록을 나눠 갖고 있다
    return listOf(blue.members, copied.members)
}
// endregion

// region broken-key
data class Tag(var name: String)

fun brokenKey(): Set<Tag> {
    val tag = Tag("여행")
    val tags = hashSetOf(tag)
    tag.name = "바다"                                        // 넣은 뒤에 바꿨다
    return tags
}
// endregion

// region invariant
@ConsistentCopyVisibility
data class Email private constructor(val value: String) {
    companion object {
        fun of(text: String): Email? {
            val trimmed = text.trim().lowercase()
            return if ("@" in trimmed) Email(trimmed) else null
        }
    }
}
// endregion

// region validated
data class Order(val menu: String, val count: Int) {
    init {
        require(count > 0) { "수량은 1 이상이어야 해요: $count" }   // copy도 여기를 지난다
    }
}
// endregion

// region hide-secret
data class Login(val user: String, val password: String) {
    override fun toString(): String = "Login(user=$user, password=***)"
}
// endregion
