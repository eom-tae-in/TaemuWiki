// 구현 세부 검증 (JVM, 기본 람다 생성 방식 = invokedynamic).
// 이 테스트가 실패하면 컴파일러·JVM 구현이 바뀐 것이다. 언어 규칙이 바뀐 것이 아니므로
// 심화 절(core.functions.deep-lambda-compilation)을 outdated로 표시하고 다시 분석한다.
package core.functions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ClosuresJvmImplTest {
    private fun capturedFieldTypes(lambda: Any): List<String> =
        lambda.javaClass.declaredFields
            .filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .map { it.type.name }

    @Test
    fun capturedVarIsWrappedInRefObject() {
        // var count는 람다 객체 안에 Ref.IntRef(상자)로 들어간다
        assertEquals(listOf("kotlin.jvm.internal.Ref\$IntRef"), capturedFieldTypes(makeCounter()))
    }

    @Test
    fun capturedValIsStoredAsPlainValue() {
        // val prefix는 값(String) 그대로 들어간다
        assertEquals(listOf("java.lang.String"), capturedFieldTypes(makeGreeter("안녕")))
    }

    @Test
    fun eachCapturingLambdaEvaluationCreatesNewObject() {
        assertNotSame(makeCounter(), makeCounter())
    }

    @Test
    fun nonCapturingLambdaIsReusedByThisJvm() {
        // HotSpot의 LambdaMetafactory 구현에서 캡처가 없는 람다 호출 지점은 같은 객체를 돌려준다(구현 세부)
        assertSame(makeAnswer(), makeAnswer())
    }

    @Test
    fun lambdaClassIsGeneratedAtRuntime() {
        // invokedynamic 람다의 클래스 이름에는 "$$Lambda"가 들어 있다(구현 세부)
        assertTrue(makeCounter().javaClass.name.contains("\$\$Lambda"), makeCounter().javaClass.name)
    }
}
