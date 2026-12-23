// 노트: 17-05_inline_프로퍼티와_@PublishedApi
package core.inlining

// region inline-property
inline val Int.isEven: Boolean
    get() = this % 2 == 0

inline val <reified T : Any> T.typeName: String
    get() = T::class.simpleName ?: "이름 없음"
// endregion

// region published-api
class Metrics {
    @PublishedApi
    internal val records = mutableListOf<String>()

    val names: List<String> get() = records.toList()

    inline fun <T> record(name: String, block: () -> T): T {
        val result = block()
        records += name
        return result
    }
}
// endregion

// region small-body
class SteadyMetrics {
    private val records = mutableListOf<String>()

    val names: List<String> get() = records.toList()

    fun add(name: String) {
        records += name
    }

    inline fun <T> record(name: String, block: () -> T): T = block().also { add(name) }
}
// endregion
