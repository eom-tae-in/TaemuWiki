// 노트: 14-06_클래스_위임
package core.delegation

// region by-hand
interface Storage {
    fun save(key: String, value: String)
    fun load(key: String): String?
    fun keys(): List<String>
}

class MemoryStorage : Storage {
    private val data = linkedMapOf<String, String>()
    override fun save(key: String, value: String) {
        data[key] = value
    }
    override fun load(key: String): String? = data[key]
    override fun keys(): List<String> = data.keys.toList()
}

class HandWrittenLogging(private val inner: Storage, private val log: MutableList<String>) : Storage {
    override fun save(key: String, value: String) {
        log += "저장 $key"
        inner.save(key, value)
    }
    override fun load(key: String): String? = inner.load(key)   // 그대로 넘기기만
    override fun keys(): List<String> = inner.keys()            // 그대로 넘기기만
}
// endregion

// region by
class LoggingStorage(
    private val inner: Storage,
    private val log: MutableList<String>,
) : Storage by inner {
    override fun save(key: String, value: String) {
        log += "저장 $key"
        inner.save(key, value)
    }
}
// endregion

// region stacking
class PrefixStorage(private val inner: Storage, private val prefix: String) : Storage by inner {
    override fun save(key: String, value: String) = inner.save(prefix + key, value)
    override fun load(key: String): String? = inner.load(prefix + key)
}

fun stacking(): List<Any?> {
    val log = mutableListOf<String>()
    val storage: Storage = PrefixStorage(LoggingStorage(MemoryStorage(), log), "user.")
    storage.save("name", "다온")
    return listOf(log, storage.load("name"), storage.keys())
}
// endregion

// region counted-list
class CountedList<T>(private val inner: MutableList<T> = mutableListOf()) : MutableList<T> by inner {
    var added = 0
        private set

    override fun add(element: T): Boolean {
        added += 1
        return inner.add(element)
    }

    override fun addAll(elements: Collection<T>): Boolean {
        added += elements.size
        return inner.addAll(elements)                       // 안쪽의 add는 우리 add가 아니다
    }
}
// endregion

// region delegate-does-not-see-override
interface Greeter {
    val name: String
    fun greet(): String
}

class PlainGreeter(override val name: String) : Greeter {
    override fun greet(): String = "안녕, $name"
}

class Renamed(inner: Greeter) : Greeter by inner {
    override val name: String = "새 이름"
}

fun delegateDoesNotSeeOverride(): List<String> {
    val renamed = Renamed(PlainGreeter("다온"))
    return listOf(renamed.name, renamed.greet())
}
// endregion
