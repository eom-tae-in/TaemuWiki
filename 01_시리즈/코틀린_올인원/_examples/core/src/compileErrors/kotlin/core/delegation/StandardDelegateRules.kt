// 노트: 14-08_lazy와_표준_위임
package core.delegation.errors

// region standard-delegate-rules
class Page {
    var body: String by lazy { "본문" } // ❌ 컴파일 오류(DELEGATE_SPECIAL_FUNCTION_MISSING)
    lateinit var port: Int // ❌ 컴파일 오류(INAPPLICABLE_LATEINIT_MODIFIER)
}
// endregion
