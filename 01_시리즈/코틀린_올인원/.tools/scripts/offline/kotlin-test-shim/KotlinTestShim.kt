// kotlin.test의 최소 대체 구현 — 보조 검증(tools/offline/verify-jvm.sh) 전용. (ADR-0004)
// 실제 빌드(Gradle)에서는 쓰지 않는다. 예제 테스트가 쓰는 API만 같은 이름·시그니처로 제공한다.
// 'kotlin' 패키지에 선언하므로 -Xallow-kotlin-package로 컴파일한다.
@file:Suppress("unused")

package kotlin.test

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Test

fun fail(message: String? = null): Nothing = throw AssertionError(message ?: "실패")

fun <T> assertEquals(expected: T, actual: T, message: String? = null) {
    if (expected != actual) fail(listOfNotNull(message, "기대: <$expected>, 실제: <$actual>").joinToString(" — "))
}

fun <T> assertNotEquals(illegal: T, actual: T, message: String? = null) {
    if (illegal == actual) fail(listOfNotNull(message, "같지 않아야 함: <$actual>").joinToString(" — "))
}

fun assertTrue(actual: Boolean, message: String? = null) {
    if (!actual) fail(message ?: "true여야 함")
}

fun assertFalse(actual: Boolean, message: String? = null) {
    if (actual) fail(message ?: "false여야 함")
}

fun assertNull(actual: Any?, message: String? = null) {
    if (actual != null) fail(listOfNotNull(message, "null이어야 함: <$actual>").joinToString(" — "))
}

fun <T : Any> assertNotNull(actual: T?, message: String? = null): T =
    actual ?: fail(message ?: "null이 아니어야 함")

fun <T> assertSame(expected: T, actual: T, message: String? = null) {
    if (expected !== actual) fail(listOfNotNull(message, "같은 객체여야 함").joinToString(" — "))
}

fun <T> assertNotSame(illegal: T, actual: T, message: String? = null) {
    if (illegal === actual) fail(listOfNotNull(message, "다른 객체여야 함").joinToString(" — "))
}

fun <T> assertContentEquals(expected: List<T>?, actual: List<T>?, message: String? = null) =
    assertEquals(expected, actual, message)

inline fun <reified T : Throwable> assertFailsWith(message: String? = null, block: () -> Unit): T {
    try {
        block()
    } catch (e: Throwable) {
        if (e is T) return e
        fail(listOfNotNull(message, "다른 예외: $e").joinToString(" — "))
    }
    fail(listOfNotNull(message, "예외가 나야 함: ${T::class.simpleName}").joinToString(" — "))
}

inline fun <reified T> assertIs(value: Any?, message: String? = null): T {
    if (value !is T) fail(listOfNotNull(message, "타입이 달라야 함: $value").joinToString(" — "))
    return value
}
