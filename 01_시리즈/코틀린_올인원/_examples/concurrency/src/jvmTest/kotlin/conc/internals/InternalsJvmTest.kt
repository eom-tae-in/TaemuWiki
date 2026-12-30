package conc.internals

import kotlin.test.Test
import kotlin.test.assertEquals

class InternalsJvmTest {
    @Test
    fun compiledShape() {
        assertEquals("Object coffee(SlowGrinder, Continuation)", signatureOf("coffee"))
        assertEquals("String makeCoffee()", signatureOf("makeCoffee"))
        assertEquals(listOf("돌아온 값은 표식: true", "이어 받음: 콩 가루 커피"), callCoffeeByHand())
    }

    @Test
    fun stackBeforeAndAfter() {
        val log = mutableListOf<List<String>>()
        val pauser = Pauser()
        later { outer(pauser, log) }
        pauser.resumeOnce()
        assertEquals(
            listOf(
                listOf("inner", "middle", "outer"),
                listOf("inner", "invokeSuspend"),
                listOf("middle", "invokeSuspend"),
                listOf("outer", "invokeSuspend"),
            ),
            log,
        )
    }
}
