// 01-04 소스 코드에서 실행까지 — 아주 작은 언어의 인터프리터, 컴파일러, 가상 머신
// 언어: 정수와 +, * 만 있고, 토큰은 띄어쓰기로 나눈다. 예: "1 + 2 * 3"
package core.foundations.computer

// region ast
/** 소스 코드를 읽어 만든 구조(구문 트리). 숫자, 덧셈, 곱셈 세 가지뿐이다. */
sealed interface Expr
data class Num(val value: Int) : Expr
data class Plus(val left: Expr, val right: Expr) : Expr
data class Times(val left: Expr, val right: Expr) : Expr
// endregion

// region parse
/** "1 + 2 * 3" 같은 글자를 구문 트리로 바꾼다. 곱셈이 덧셈보다 먼저 묶인다. 실행은 하지 않는다. */
fun parse(source: String): Expr {
    val tokens = source.split(" ").filter { it.isNotEmpty() }
    var pos = 0
    fun number(): Expr {
        if (pos >= tokens.size) error("식이 끝났는데 숫자가 더 필요해요")
        val token = tokens[pos++]
        return Num(token.toIntOrNull() ?: error("숫자가 와야 할 자리에 '$token'이 있어요"))
    }
    fun term(): Expr {
        var e = number()
        while (pos < tokens.size && tokens[pos] == "*") { pos++; e = Times(e, number()) }
        return e
    }
    fun expr(): Expr {
        var e = term()
        while (pos < tokens.size && tokens[pos] == "+") { pos++; e = Plus(e, term()) }
        return e
    }
    val result = expr()
    if (pos != tokens.size) error("이해할 수 없는 부분: '${tokens[pos]}'")
    return result
}
// endregion

// region interpret
/** 인터프리터: 구문 트리를 따라가며 그 자리에서 바로 계산한다. */
fun interpret(e: Expr): Int = when (e) {
    is Num -> e.value
    is Plus -> interpret(e.left) + interpret(e.right)
    is Times -> interpret(e.left) * interpret(e.right)
}
// endregion

// region compile
/** 컴파일러: 구문 트리를 스택 기계용 명령어(바이트코드) 목록으로 번역한다. 계산은 하지 않는다. */
fun compile(e: Expr): List<String> = when (e) {
    is Num -> listOf("PUSH ${e.value}")
    is Plus -> compile(e.left) + compile(e.right) + "ADD"
    is Times -> compile(e.left) + compile(e.right) + "MUL"
}
// endregion

// region vm
/** 가상 머신: 바이트코드를 하나씩 실행한다. PUSH는 값을 스택에 쌓고, ADD·MUL은 위의 두 값을 꺼내 계산한 결과를 쌓는다. */
fun runBytecode(code: List<String>, trace: MutableList<String>? = null): Int {
    val stack = ArrayDeque<Int>()
    for (instruction in code) {
        when {
            instruction.startsWith("PUSH ") -> stack.addLast(instruction.removePrefix("PUSH ").toInt())
            instruction == "ADD" -> { val b = stack.removeLast(); val a = stack.removeLast(); stack.addLast(a + b) }
            instruction == "MUL" -> { val b = stack.removeLast(); val a = stack.removeLast(); stack.addLast(a * b) }
            else -> error("알 수 없는 명령어: $instruction")
        }
        trace?.add("$instruction → ${stack.joinToString(prefix = "[", postfix = "]")}")
    }
    return stack.single()
}
// endregion

// region pipeline
fun pipeline(source: String): Pair<Int, Int> {
    val tree = parse(source)              // ① 글자 → 구조: 인터프리터와 컴파일러가 함께 쓰는 앞단계
    val byInterpreter = interpret(tree)   // ② 인터프리터: 구조를 따라가며 바로 계산한다
    val bytecode = compile(tree)          // ③ 컴파일러: 구조를 명령어로 번역만 한다
    val byVm = runBytecode(bytecode)      // ④ 가상 머신: 번역된 명령어를 실행한다
    return byInterpreter to byVm
}
// endregion
