// 노트: 23-09_그_밖의_실험_기능
package preview.others.errors

// region const
const val FIRST = "귤,배".substringBefore(",") // ❌ 컴파일 오류(CONST_VAL_WITH_NON_CONST_INITIALIZER)
// endregion
