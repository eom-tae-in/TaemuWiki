// 노트: 13-11_value_class. 실행 중에 감싼 객체가 남는지 JVM 리플렉션으로 확인한다.
package core.classes

// region signatures
fun plain(id: UserId): Int = id.value
fun maybe(id: UserId?): Int = id?.value ?: -1

fun parameterTypes(): List<String> =
    Class.forName("core.classes.ValueClassBoxingKt").declaredMethods
        .filter { it.name.startsWith("plain") || it.name.startsWith("maybe") }
        .map { it.name.substringBefore('-') + "(" + it.parameterTypes.single().simpleName + ")" }
        .sorted()
// endregion
