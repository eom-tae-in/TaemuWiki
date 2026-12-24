package core.idioms

import kotlin.test.Test
import kotlin.test.assertEquals

class LostAndFoundTest {
    private val items = listOf(
        Lost("우산", "정문", "하나"),
        Lost("모자", "식당"),
        Lost("장갑", "정문"),
    )

    @Test
    fun bothShapesGiveTheSameNotice() {
        for (place in listOf("정문", "식당", "옥상")) {
            assertEquals(noticeLong(items, place), notice(items, place))
        }
        assertEquals("우산(하나), 장갑(주인 모름)", notice(items, "정문"))
        assertEquals("없음", notice(items, "옥상"))
    }

    @Test
    fun letThenElvisMixesTwoReasons() {
        assertEquals("하나둘", callByLet("하나"))
        assertEquals("주인을 몰라요", callByLet(null))
        assertEquals("주인을 몰라요", callByLet("두리"))
        assertEquals("두리 님", callByWhen("두리"))
        assertEquals("주인을 몰라요", callByWhen(null))
    }

    @Test
    fun namedStepsKeepTheAnswer() {
        for (list in listOf(items, items.take(2), emptyList())) {
            assertEquals(shelfClever(list), shelf(list))
        }
        assertEquals("정문 2개", shelf(items))
    }

    @Test
    fun alsoSwapsTwoVariables() {
        assertEquals("나" to "가", swapped("가", "나"))
    }
}
