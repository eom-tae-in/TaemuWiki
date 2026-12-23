package core.types

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class WhatTypesDoTest {
    @Test
    fun looseVersionAcceptsNonsense() {
        assertEquals("4500 → 민지: 준호원", transferLoose("4500", "민지", "준호"))
        assertEquals("민지 → 준호: 4500원", transfer(Account("민지"), Account("준호"), 4_500))
    }

    @Test
    fun someRulesAreCheckedAtRuntime() {
        assertEquals(9_000, discounted(10_000, 10))
        assertFailsWith<IllegalArgumentException> { discounted(10_000, 150) }
    }

    @Test
    fun nullableResultMustBeHandled() {
        assertEquals("라테: 4500원", priceLabel("라테"))
        assertEquals("케이크: 메뉴에 없어요", priceLabel("케이크"))
    }
}

class TypeHierarchyTest {
    @Test
    fun anyHoldsEverything() {
        assertEquals(listOf("정수 1", "문자열 둘", "null"), mixedBag.take(3).map { kindOf(it) })
        assertTrue(kindOf(mixedBag[3]).startsWith("그 밖의 값") || kindOf(mixedBag[3]) == "정수 4")
    }

    @Test
    fun unit() {
        assertEquals("결과: kotlin.Unit", unitIsAValue())
        assertEquals(listOf(Unit, Unit), runTwice { })
        assertEquals(listOf(7, 7), runTwice { 7 })
    }

    @Test
    fun nothing() {
        assertEquals(8080, portOf("8080"))
        assertEquals("포트가 비어 있어요", assertFailsWith<IllegalStateException> { portOf(null) }.message)
        assertEquals("숫자가 아니에요: 팔공", assertFailsWith<IllegalStateException> { portOf("팔공") }.message)
        assertEquals(1, nothingFitsEverywhere(true))
        assertFailsWith<IllegalArgumentException> { nothingFitsEverywhere(false) }
    }

    @Test
    fun subtypes() {
        assertEquals(listOf(3, "가+나"), subtypeNotSubclass())
        assertEquals(listOf("2", "2", "2", "1"), commonSupertypes(true))
        assertFailsWith<IllegalStateException> { commonSupertypes(false) }
    }
}

class TypeInferenceTest {
    @Test
    fun inferredTypes() {
        assertEquals("3 개, 13500 원, 라테", localInference())
        assertEquals(listOf<Any>(11, 11L, 0, 6L), expectedType())
        assertEquals(listOf(2, 1, 4, 4, 2), lambdaInference())
    }

    @Test
    fun builders() {
        val names: List<String> = menuNames(includeTea = true)
        val stock: Map<String, Int> = stockByName()
        assertEquals(listOf("라테", "차"), names)
        assertEquals(3, stock["라테"])
    }

    @Test
    fun surprisingAndPublic() {
        assertEquals(listOf<Any>(3.5, 3.5), surprising())
        val board = MenuBoard(mapOf("차" to 4_000, "라테" to 4_500))
        assertEquals(listOf("라테", "차"), board.names())
        assertNull(board.priceOf("케이크"))
    }
}

class ChecksAndCastsTest {
    @Test
    fun checks() {
        assertEquals(listOf(3, 2, 7, -1), listOf("코틀린", listOf(1, 2), 7, true).map { sizeOf(it) })
    }

    @Test
    fun casts() {
        assertEquals("글", castOrThrow("글"))
        assertFailsWith<ClassCastException> { castOrThrow(listOf(1)) }
        assertNull(castOrNull(listOf(1)))
        assertNull(castOrNull(null))
        assertEquals("이름 없음", nameOf(listOf(1)))
        val text = "그대로"
        assertSame<Any>(text, upcastIsFree(text))
    }

    @Test
    fun settings() {
        val raw = mapOf("user" to "민지", "retries" to "다섯", "tags" to listOf("a", 1, "b"))
        assertEquals("민지, 재시도 3번, 태그 [a, b]", readSettings(raw))
        assertEquals("손님, 재시도 3번, 태그 []", readSettings(emptyMap()))
    }

    @Test
    fun polymorphism() {
        assertEquals(10.0, totalArea(listOf(Square(2.0), Rectangle(2.0, 3.0))))
        assertEquals(4.0, areaByChecking(Square(2.0)))
        assertFailsWith<IllegalStateException> { areaByChecking("원") }
    }

    @Test
    fun uncheckedCastPassesButFilterIsHonest() {
        assertEquals(2, pretendStrings(listOf("a", 1)).size)
        assertEquals(listOf("a"), onlyStrings(listOf("a", 1)))
    }
}

class NumbersInDepthTest {
    @Test
    fun sizes() {
        assertEquals(listOf<Any>(127.toByte(), 32767.toShort(), 2147483647, 9223372036854775807L, 32, 64), ranges())
    }

    @Test
    fun conversions() {
        assertEquals(listOf<Any>((-126).toByte(), -1294967296, 3, -3, Int.MAX_VALUE, 0), narrowing())
        assertEquals(listOf<Any>(3, 4, 3, -2, 4_000_000_000L), rounding())
    }

    @Test
    fun overflow() {
        assertEquals(-147483648, midpointWrong(2_000_000_000, 2_000_000_000))
        assertEquals(2_000_000_000, midpoint(2_000_000_000, 2_000_000_000))
        assertNull(addOrNull(Int.MAX_VALUE, 1))
        assertEquals(3, addOrNull(1, 2))
        assertEquals(Int.MIN_VALUE to Int.MIN_VALUE, negationTrap())
    }

    @Test
    fun floatingPoint() {
        assertEquals(listOf<Any>(false, true, true), precision().take(3))
        assertEquals(9_007_199_254_740_992L, precision()[4])
        assertEquals(listOf<Any>(true, true, false, true), special())
        assertFalse(sameAsDouble(Double.NaN, Double.NaN))
        assertTrue(sameAsAny(Double.NaN, Double.NaN))
        assertTrue(sameAsDouble(0.0, -0.0))
        assertFalse(sameAsAny(0.0, -0.0))
    }

    @Test
    fun unsignedNumbers() {
        assertEquals(listOf<Any>(4294967295u, 4294967295u, 4294967295u, 200, -56), unsigned())
    }
}

class EqualityTest {
    @Test
    fun twoKinds() {
        assertEquals(listOf(true, true, false, false), twoQuestions())
        assertEquals(Point(1, 2), Point(1, 2))
        assertEquals(1, setOf(Point(1, 2), Point(1, 2)).size)
        assertEquals(Seat('A', 3), Seat('A', 3))
        assertTrue(nullSafe(null, null))
        assertFalse(nullSafe(null, "a"))
    }

    @Test
    fun brokenContract() {
        assertEquals(BrokenPoint(1, 2), BrokenPoint(1, 2))
        val (before, _, stillInside) = lostInTheSet()
        assertTrue(before && stillInside)   // 가운데 값은 플랫폼의 해시 테이블에 따라 달라진다
    }

    @Test
    fun arraysAndCollections() {
        assertEquals(listOf(false, true, true), arrays())
        assertEquals(listOf(true, false, true, false), collections())
    }
}

class TypeAliasesTest {
    @Test
    fun aliases() {
        assertEquals("차차", sameType())
        assertTrue(acceptAll(mapOf("라테" to 2)) { menu, count -> menu == "라테" && count < 10 })
        assertEquals("사용자 7의 주문 42 취소", cancel(user = 7, order = 42))
        assertEquals("사용자 42의 주문 7 취소", cancel(42, 7))
        assertEquals("사용자 7의 주문 42 취소", cancelSafely(SafeUserId(7), SafeOrderId(42)))
        assertEquals(3, countAll(mapOf("a" to listOf(1, 2), "b" to listOf(3))))
    }

    @Test
    fun nested() {
        val map = SeatMap()
        map.addRow(frontRow())
        assertEquals(2, map.emptySeats())
    }
}

class TypesReviewTest {
    @Test
    fun quizAnswers() {
        assertEquals(listOf("3", "a가 없어요"), listOf(quizInference(true), quizInference(false)))
        assertEquals(listOf(false, true, false, false, true), quizEquality())
        assertEquals(listOf("두 배는 6", "정수가 아니에요"), listOf(quizCast(3), quizCast("3")))
    }

    @Test
    fun orderLines() {
        val line = toOrderLine(mapOf("menu" to "라테", "count" to 3, "price" to 1_500_000_000))
        assertEquals(OrderLine("라테", 3, 1_500_000_000), line)
        assertEquals(4_500_000_000, line.amount)
        assertEquals("잘못된 줄: count", assertFailsWith<IllegalArgumentException> { toOrderLine(mapOf("menu" to "라테")) }.message)
    }
}
