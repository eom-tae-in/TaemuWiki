// 노트: 14-08_lazy와_표준_위임
package core.delegation

import kotlin.properties.Delegates

// region lazy
class Dictionary(private val load: () -> List<String>) {
    val words: List<String> by lazy { load() }
}

fun lazyOnce(): List<Int> {
    var loads = 0
    val dictionary = Dictionary { loads += 1; listOf("가", "나") }
    val before = loads
    val total = dictionary.words.size + dictionary.words.size
    return listOf(before, total, loads)
}
// endregion

// region lazy-failure
fun lazyRetriesAfterFailure(): List<String> {
    var tries = 0
    val connection by lazy {
        tries += 1
        check(tries > 1) { "연결 실패 $tries" }
        "연결됨 $tries"
    }
    val first = runCatching { connection }.exceptionOrNull()?.message.orEmpty()
    return listOf(first, connection, connection)
}
// endregion

// region observable-and-vetoable
class Volume(log: MutableList<String>) {
    var level: Int by Delegates.observable(5) { property, old, new ->
        log += "${property.name}: $old → $new"              // 바뀐 뒤에 알려 준다
    }

    var limit: Int by Delegates.vetoable(10) { _, _, new ->
        new in 0..10                                        // false면 없던 일이 된다
    }
}

fun observableAndVetoable(): List<Any> {
    val log = mutableListOf<String>()
    val volume = Volume(log)
    volume.level = 7
    volume.level = 7
    volume.limit = 99
    volume.limit = 3
    return listOf(log, volume.limit)
}
// endregion

// region map
class Profile(values: Map<String, Any?>) {
    val name: String by values
    val age: Int by values
}

class Draft(val values: MutableMap<String, Any?> = mutableMapOf()) {
    var title: String by values
}
// endregion

// region another-property
class Video {
    var durationSeconds: Int = 0

    @Deprecated("durationSeconds를 쓰세요", ReplaceWith("durationSeconds"))
    var length: Int by this::durationSeconds
}
// endregion

// region not-null
class Server {
    var port: Int by Delegates.notNull()                    // lateinit은 Int에 못 쓴다
}
// endregion

// region lazy-snapshot
class Greeting(var name: String) {
    val text: String by lazy { "안녕, $name" }
}

fun lazySnapshot(): List<String> {
    val greeting = Greeting("다온")
    val first = greeting.text
    greeting.name = "하람"
    return listOf(first, greeting.text)
}
// endregion
