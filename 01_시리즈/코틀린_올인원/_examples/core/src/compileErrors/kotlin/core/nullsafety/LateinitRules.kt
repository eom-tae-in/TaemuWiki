// 노트: 11-05_lateinit과_지연_초기화
package core.nullsafety.errors

// region lateinit-rules
class LateinitRules {
    lateinit var count: Int // ❌ 컴파일 오류(INAPPLICABLE_LATEINIT_MODIFIER)
    lateinit var memo: String? // ❌ 컴파일 오류(INAPPLICABLE_LATEINIT_MODIFIER)
    lateinit val title: String // ❌ 컴파일 오류(INAPPLICABLE_LATEINIT_MODIFIER)
}
// endregion
