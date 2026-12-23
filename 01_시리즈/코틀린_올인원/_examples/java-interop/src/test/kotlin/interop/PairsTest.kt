package interop

import interop.pairs.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** 99-03 대응표의 근거. 짝지은 코드의 결과가 같은지, 다르다고 적은 것은 정말 다른지 확인한다. */
class PairsTest {
    private val orders = listOf(
        Order("하늘", "라떼", 5_000),
        Order("바다", "모카", 6_000),
        Order(null, "라떼", 5_500),
        Order("하늘", "모카", 6_500),
    )

    @Test
    fun sameResult() {
        assertEquals(listOf("하늘: 11500원", "바다: 6000원"), report(orders))
        assertEquals(JavaWay.report(orders), report(orders))
        for (count in listOf(9, 10)) assertEquals(JavaWay.size(count), size(count))
        for (value in listOf("라떼", "", 3, 0, 1.5)) assertEquals(JavaWay.describe(value), describe(value))
        for (city in listOf(" 서울 ", "  ", null)) assertEquals(JavaWay.cityOrUnknown(city), cityOrUnknown(city))
        assertEquals(JavaWay.countdown(), countdown())
        val numbers = listOf(1, 2, 3, 4)
        assertEquals(JavaWay.split(numbers).let { it[true] to it[false] }, split(numbers))
        assertEquals(JavaWay.sorted(orders), sorted(orders))
        assertEquals(JavaWay.index(listOf("가방", "가위", "나비")), index(listOf("가방", "가위", "나비")))
        assertEquals(JavaWay.sumOfSquares(5), sumOfSquares(5))
    }

    @Test
    fun sameLookDifferentResult() {
        assertEquals(false to true, JavaWay.sameText() to sameText())
        assertEquals(emptyList<String>() to listOf("2026", "12", "24"), JavaWay.splitByDot() to splitByDot())
        assertEquals(listOf("라떼", "모카") to listOf("라떼", "모카", "", ""), JavaWay.splitByComma() to splitByComma())
        assertEquals(listOf(3, 1) to listOf(3, 2), JavaWay.removeOne() to removeOne())
        assertEquals<Pair<Any, Any>>(98 to 'b', JavaWay.nextLetter() to nextLetter())
    }

    @Test
    fun duplicateKeys() {
        val error = assertFailsWith<IllegalStateException> { JavaWay.byMenu(orders) }
        println("자바 toMap: ${error.message}")
        assertEquals(listOf(5_500, 6_500), byMenu(orders).values.map { it.price })
    }

    @Test
    fun groupOrder() {
        val words = listOf("바나나", "사과", "감", "포도", "귤")
        println("자바 groupingBy: ${JavaWay.groupKeys(words)}")
        assertEquals(words, groupKeys(words))
    }

    @Test
    fun oneByOneOrStageByStage() {
        val oneByOne = listOf("거르기 1", "바꾸기 1", "거르기 2", "바꾸기 2")
        assertEquals(oneByOne, JavaWay.streamOrder(listOf(1, 2)))
        assertEquals(oneByOne, sequenceOrder(listOf(1, 2)))
        assertEquals(listOf("거르기 1", "거르기 2", "바꾸기 1", "바꾸기 2"), listOrder(listOf(1, 2)))
    }

    @Test
    fun arraysAndText() {
        val error = assertFailsWith<ArrayStoreException> { JavaWay.storeWrongType() }
        println("자바 배열: ${error.message}")
        assertEquals("첫 줄\n  둘째 줄\t끝\n", JavaWay.textBlock())
        assertEquals("첫 줄\n  둘째 줄\\t끝", rawText())
    }
}
