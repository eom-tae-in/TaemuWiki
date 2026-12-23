// 노트: 40-06_자바_프로젝트의_코틀린_전환
package interop

import interop.moving.Item
import interop.moving.JavaReceipt
import interop.moving.literalSummary
import interop.moving.summary
import kotlin.test.Test
import kotlin.test.assertEquals

// region same-answer
class ReceiptTest {
    private val carts = listOf(
        emptyList(),
        listOf(Item("책", 12_000), Item("펜", 1_500)),
        listOf(Item("스티커", 0), Item("책", 12_000), Item("엽서", 0)),
    )

    @Test
    fun kotlinAnswersLikeJava() = carts.forEach { cart ->
        assertEquals(JavaReceipt.summary(cart), literalSummary(cart))
        assertEquals(JavaReceipt.summary(cart), summary(cart))
    }
}
// endregion
