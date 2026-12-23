// 노트: 12-09_fun_interface와_SAM_변환
package core.functions.errors

// region fun-interface-rules
interface OrdinaryRule { fun apply(price: Int): Int }

fun interface TwoJobs { // ❌ 컴파일 오류(FUN_INTERFACE_WRONG_COUNT_OF_ABSTRACT_MEMBERS)
    fun open()
    fun close()
}

fun interface IsValidName { fun check(text: String): Boolean }
fun interface IsValidEmail { fun check(text: String): Boolean }

fun useRule(rule: OrdinaryRule) {}
fun useName(rule: IsValidName) {}

fun funInterfaceRules(emailRule: IsValidEmail) {
    useRule { price: Int -> price / 2 } // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    useName(emailRule) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
}
// endregion
