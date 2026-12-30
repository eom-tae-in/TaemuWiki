package exercise.migration

import kotlin.test.Test
import kotlin.test.assertEquals

// 자바와 코틀린이 서로를 부르는 테스트를 세 개 이상 더해요. 아래는 모양을 보여 주는 예예요.
class MyInteropTest {
    @Test
    fun javaCanUseTheShortConstructor() {
        assertEquals(1, Counter(MemberBook(emptyMap()), emptyMap()).sample().count)
    }
}
