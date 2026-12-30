// 노트: 13-05_인터페이스와_기본_구현
package core.classes

// region contract
interface MessageSender {
    val channel: String                                     // 저장하지 않는다. 있다고 약속만 한다
    fun send(to: String, text: String): Boolean

    fun sendAll(people: List<String>, text: String): Int =  // 기본 구현
        people.count { send(it, text) }
}

class EmailSender : MessageSender {
    override val channel: String = "메일"
    val sent = mutableListOf<String>()

    override fun send(to: String, text: String): Boolean {
        if ("@" !in to) return false
        sent += "$to: $text"
        return true
    }
}
// endregion

// region fake
class FakeSender(private val succeed: Boolean) : MessageSender {
    override val channel: String get() = "가짜"
    override fun send(to: String, text: String): Boolean = succeed
}

fun remind(sender: MessageSender, people: List<String>): String {
    val count = sender.sendAll(people, "내일 모여요")
    return "${sender.channel} ${count}명"
}
// endregion

// region computed-property
interface Named {
    val firstName: String
    val lastName: String
    val fullName: String get() = "$lastName$firstName"      // 부를 때마다 계산한다
}

class Person(override val firstName: String, override val lastName: String) : Named
// endregion

// region small-interfaces
interface Readable { fun read(): String }
interface Writable { fun write(text: String) }

class Memo : Readable, Writable {
    private var content = ""
    override fun read(): String = content
    override fun write(text: String) { content = text }
}

fun preview(source: Readable): String = source.read().take(5)   // 읽기만 필요하다고 말한다
// endregion
