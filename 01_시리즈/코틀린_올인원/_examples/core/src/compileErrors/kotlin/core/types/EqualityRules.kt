// 노트: 10-06_동등성과_equals·hashCode
package core.types.errors

// region equality-rules
fun equalityRules(count: Int, name: String): Boolean {
    return count == name // ❌ 컴파일 오류(EQUALITY_NOT_APPLICABLE)
}
// endregion
