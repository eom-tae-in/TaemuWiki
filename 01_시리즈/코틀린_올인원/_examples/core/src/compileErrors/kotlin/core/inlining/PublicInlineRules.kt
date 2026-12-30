// 노트: 17-05_inline_프로퍼티와_@PublishedApi
package core.inlining.errors

// region public-api
class Metrics {
    private val secret = mutableListOf<String>()
    internal val records = mutableListOf<String>()

    inline fun first(name: String, block: () -> Unit) {
        block()
        secret += name // ❌ 컴파일 오류(NON_PUBLIC_CALL_FROM_PUBLIC_INLINE)
    }

    inline fun second(name: String, block: () -> Unit) {
        block()
        records += name // ❌ 컴파일 오류(NON_PUBLIC_CALL_FROM_PUBLIC_INLINE)
    }
}
// endregion

// region inline-property
inline val limit: Int = 3 // ❌ 컴파일 오류(INLINE_PROPERTY_WITH_BACKING_FIELD)
// endregion
