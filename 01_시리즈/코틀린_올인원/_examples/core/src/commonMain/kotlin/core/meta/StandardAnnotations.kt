// 노트: 22-02_표준_어노테이션
package core.meta

// region deprecated
@Deprecated("이름을 바꿨어요. greet를 써요", ReplaceWith("greet(name)"))
fun sayHello(name: String): String = greet(name)

fun greet(name: String): String = "안녕, $name"
// endregion

// region suppress
@Suppress("UNCHECKED_CAST")
fun <T> Map<String, Any>.getAs(key: String): T = getValue(key) as T
// endregion

// region opt-in
@RequiresOptIn("아직 다듬는 중이라 다음 판에서 바뀔 수 있어요")
annotation class TrialApi

@TrialApi
fun recommend(): String = "떡국"

@OptIn(TrialApi::class)
fun menuOfTheDay(): String = recommend()
// endregion
