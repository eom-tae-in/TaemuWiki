package core.extensions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExtensionsTest {
    @Test
    fun functions() {
        assertEquals(listOf("다하", "다하"), listOf(byUtil, byExtension))
        assertEquals(listOf("다*", "다*"), listOf(nestedCall("다온 하람"), chainedCall("다온 하람")))
        assertEquals(listOf("정사각형", "도형", "9"), dispatchExample())
        assertEquals(listOf(10, 30), memberWinsExample())
        assertTrue(Account(10).canPayAll(listOf(3, 7)))
    }

    @Test
    fun properties() {
        assertEquals(3, counted)
        assertEquals(50 to 0.5, ratioExample())
        assertEquals("나", listOf("가", "나", "다").middle)
        assertNull(emptyList<Int>().middle)
        assertEquals(listOf<String?>("가나", "가나다라"), freshExample())
    }

    @Test
    fun receivers() {
        assertEquals("안녕, 다온 안녕, 다온", Greeter("다온").greetTwice())
        assertEquals("다온카페 4500원", shopTag)
        assertEquals(listOf(2, 2, 100), Badge("새싹").show())
        assertEquals("좌석 A3 1관", seatTicket)
        assertEquals(listOf(3, 2), nearestWins())
        assertEquals(listOf("보통: 도형", "빠른: 도형"), senderExamples())
    }

    @Test
    fun nullableAndGeneric() {
        assertEquals(listOf("다온", "손님", "손님"), orGuestExamples())
        assertEquals(listOf(null, null, 0), nullableCallExamples(null))
        assertEquals(1 to 3, listOf(1, 2, 3).ends())
        assertNull(emptyList<Int>().ends())
        assertTrue(listOf(1, 2, 2).isSorted())
        assertFalse(listOf("나", "가").isSorted())
        assertEquals(2, listOf(1, 2, 3).average2())
        assertEquals(listOf("초안 준비됨") to 1, loggedExample())
        assertEquals(25, warm)
    }

    @Test
    fun lambdasWithReceiver() {
        assertEquals(listOf("안녕!", "안녕!"), listOf(withArgument, withReceiver))
        assertEquals(listOf(3, 3, 3), interchangeable())
        assertEquals(listOf("가!", "나!"), shoutAll)
        assertEquals("라테 4500, 작은 모카 5000, 큰 모카 5000", menuExample())
        assertEquals(listOf(2, 1), outerIsVisible())
    }

    @Test
    fun scopeFunctions() {
        assertEquals(listOf<Any>(2, 2, 2, "부산", "제주"), fiveResults())
        assertEquals(listOf("안녕, 온", "안녕하세요"), listOf(greetingFor("온"), greetingFor(null)))
        val log = mutableListOf<String>()
        assertEquals(1, prepare(log).bags)
        assertEquals(listOf("준비 끝: 부산, 가방 1개"), log)
        assertEquals(9, totalOf(Receipt(listOf(4, 6), 1)))
        assertEquals(30, limit)
        assertEquals(listOf(80, 8080, 8080), listOf("80", "99999", "가").map(::parsePort))
        assertEquals(listOf("다온", "이름 없음"), listOf("다온", " ").map(::visibleName))
        log.clear()
        assertEquals("없음", trap("다온", log))
        assertEquals(listOf("찾음 다온", "없음 쪽도 실행됨"), log)
        val (first, second) = Traveler("가", "부산") to Traveler("나", "제주")
        assertEquals("부산 → 제주", confusing(first, second))
        assertEquals("부산 → 제주", clear(first, second))
        assertEquals("서울", shadowing().city)
    }

    @Test
    fun contextParameters() {
        assertEquals(listOf("저장 라테", "저장 모카"), saveExample())
        assertEquals(listOf("저장 context", "저장 with", "저장 마감"), threeSources())
        assertEquals(listOf("4000원", "4천 원"), priceExamples())
        assertEquals(1 to listOf("주문 라테", "저장 라테", "모두 1건"), functionTypeExample())
        assertEquals(2 to 1, nearestExample())
        val logger = MemoryLogger()
        Orders().place("라테", logger)
        Cashier(logger).open()
        assertEquals(listOf("확인 라테", "저장 라테", "영업 시작"), logger.lines)
    }

    @Test
    fun design() {
        val playlist = Playlist(listOf("봄"))
        playlist.addAll(listOf("여름", "가을"))
        assertEquals(listOf("봄", "여름", "가을"), playlist.titles())
        assertFalse(playlist.isEmpty())
        assertFailsWith<IllegalArgumentException> { playlist.add(" ") }
        assertEquals(listOf(3, 3), listOf("주문 3건".toOrderCount(), OrderLine("주문 3건").count()))
        assertEquals(listOf("온", "회원 7"), listOf(UserRow(1, "온"), UserRow(7, null)).map { it.toCard().title })
    }

    @Test
    fun review() {
        assertEquals(listOf("음료/음료", "음료/차", "차/차"), quizDispatch())
        assertEquals(listOf(2, 10, 30), Outer(10).quiz())
        assertEquals("[월]\n  7000원\n[화]\n  쉬는 날", salesReport(mapOf("월" to listOf(3_000, 4_000), "화" to emptyList())))
    }
}
