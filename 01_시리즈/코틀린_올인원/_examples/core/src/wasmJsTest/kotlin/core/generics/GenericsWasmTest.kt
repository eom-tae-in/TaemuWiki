// 15-05 예제의 Wasm 동작. 오염된 목록을 읽는 것은 잡을 수 없는 "RuntimeError: illegal cast"로 끝나서 테스트에 넣지 않는다.
package core.generics

import kotlin.test.Test
import kotlin.test.assertEquals

class GenericsWasmTest {
    @Test
    fun explicitCastIsChecked() {
        assertEquals("실행하다가 멈춤", anyBoxMistake())
    }

    @Test
    fun typeNames() {
        assertEquals("kotlin.collections.List<kotlin.String?>", fullTypeOf<List<String?>>())
    }
}
