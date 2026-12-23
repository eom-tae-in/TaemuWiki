// 노트: 11-07_플랫폼_타입_미리보기
package core.nullsafety

// region unmarked
fun settingLength(key: String): Int {
    val value = System.getProperty(key)      // 타입을 적지 않으면 플랫폼 타입 String!
    return value.length                      // 컴파일러가 말리지 않는다
}
// endregion

// region nullable
fun settingOrDefault(key: String): String {
    val value: String? = System.getProperty(key)     // "없을 수 있다"고 우리가 적는다
    return value ?: "기본값"
}
// endregion

// region non-null
fun settingStrict(key: String): String {
    val value: String = System.getProperty(key)      // "꼭 있다"고 우리가 장담한다
    return value.trim()
}
// endregion

// region null-in-list
fun nullInList(): List<String> = java.util.Arrays.asList("가", null, "다")

fun lengths(names: List<String>): List<Int> = names.map { it.length }
// endregion
