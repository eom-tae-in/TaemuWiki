package exercise.settings

/** Key<T>마다 T만 들어가는 맵. 확인하지 않는 캐스트는 이 파일에만 있다 */
internal class TypedValues private constructor(private val values: MutableMap<Key<*>, Any>) {
    constructor() : this(mutableMapOf())

    val names: Set<String> get() = values.keys.mapTo(mutableSetOf()) { it.name }

    operator fun <T : Any> set(key: Key<T>, value: T) {
        values[key] = value
    }

    @Suppress("UNCHECKED_CAST") // set이 Key<T>에 T만 넣는다
    operator fun <T : Any> get(key: Key<T>): T? = values[key] as T?

    fun copy(): TypedValues = TypedValues(values.toMutableMap())
}
