// 02-02 §9 플랫폼 동작 검증 (JVM 전용): 해시 집합의 키를 바꾼 뒤의 조회 결과
// Kotlin/JVM의 HashSet은 java.util.HashSet이고, 원소를 넣을 때 계산한 해시를 함께 저장해 두므로
// 내용이 바뀐 원소를 새 해시로 찾지 못한다. 같은 코드가 JS·Wasm·linuxX64에서는 true를 돌려줬다(CI, Kotlin 2.4.21).
package core.foundations.memory

import kotlin.test.Test
import kotlin.test.assertFalse

class ValuesAndReferencesJvmTest {
    @Test
    fun jvmHashSetDoesNotFindMutatedKey() {
        assertFalse(lookUpAfterMutation())
    }
}
