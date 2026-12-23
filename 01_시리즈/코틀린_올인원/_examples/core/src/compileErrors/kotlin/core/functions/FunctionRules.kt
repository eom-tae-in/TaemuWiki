// 노트: 12-01_함수_선언_기초
package core.functions.errors

// region function-rules
class Cup(var amount: Int)

fun refill(cup: Cup) {
    cup.amount = 100
    cup = Cup(100) // ❌ 컴파일 오류(VAL_REASSIGNMENT)
}

fun area(width: Int, height: Int): Int {
    width * height
} // ❌ 컴파일 오류(NO_RETURN_IN_FUNCTION_WITH_BLOCK_BODY)

fun name() {
    return "코틀린" // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)
}

fun factorial(n: Int) = if (n <= 1) 1 else n * factorial(n - 1) // ❌ 컴파일 오류(TYPECHECKER_HAS_RUN_INTO_RECURSIVE_PROBLEM)
// endregion
