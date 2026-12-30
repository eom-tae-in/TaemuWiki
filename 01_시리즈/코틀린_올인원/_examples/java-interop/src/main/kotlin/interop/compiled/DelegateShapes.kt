// 노트: 14-10_위임_프로퍼티의_JVM_컴파일(심화)
package interop.compiled

import kotlin.reflect.KProperty

// region logged
class Logged(private var value: String) {
    operator fun getValue(owner: Any?, property: KProperty<*>): String {
        println("${property.name} 읽음")
        return value
    }
    operator fun setValue(owner: Any?, property: KProperty<*>, new: String) {
        value = new
    }
}

class Profile {
    var nickname: String by Logged("손님")
}
// endregion

// region lazy
class Report {
    val body: String by lazy { "본문" }
}
// endregion

// region to-property
class Settings(var fontSize: Int) {
    @Deprecated("fontSize를 쓰세요")
    var size: Int by ::fontSize
}
// endregion

// region map
class Row(values: Map<String, Any?>) {
    val title: String by values
}
// endregion

// region local
fun greet(name: String): String {
    val greeting by lazy { "안녕, $name" }
    return if (name.isEmpty()) "…" else greeting
}
// endregion

private object Empty

// region small-lazy
@Suppress("UNCHECKED_CAST")
class SmallLazy<out T>(private var compute: (() -> T)?) {
    @Volatile private var stored: Any? = Empty

    val value: T
        get() {
            if (stored !== Empty) return stored as T
            return synchronized(this) {
                if (stored === Empty) {
                    stored = compute!!()
                    compute = null
                }
                stored as T
            }
        }
}
// endregion
