// 노트: 17-06_inline_사용_판단_기준
package core.inlining

// region thin-shell
class Cache {
    private val values = mutableMapOf<String, String>()

    var saves = 0
        private set

    fun find(key: String): String? = values[key]

    fun save(key: String, value: String): String {
        require(key.isNotBlank()) { "열쇠가 비었어요" }
        saves++
        values[key] = value
        return value
    }

    inline fun getOrSave(key: String, make: () -> String): String = find(key) ?: save(key, make())
}
// endregion

// region nothing-to-inline
@Suppress("NOTHING_TO_INLINE")
inline fun Int.plusTax(): Int = this + this / 10
// endregion

// region lazy-message
inline fun debug(enabled: Boolean, log: MutableList<String>, message: () -> String) {
    if (enabled) log += message()
}
// endregion
