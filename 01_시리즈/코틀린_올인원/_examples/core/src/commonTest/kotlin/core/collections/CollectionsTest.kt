package core.collections

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CollectionsTest {
    @Test
    fun collectionTypes() {
        assertEquals(listOf("3개, 합 1100", "2개, 합 800", "2개, 합 800"), totals())
        assertEquals(listOf("가", "나", "다") to listOf("가", "나"), viewOrCopy())
        assertEquals("여름" to 1, shallowCopy())
        assertEquals(listOf(true, false, true), equality())
        val playlist = Playlist().apply { add("봄") }
        val live = playlist.live
        val snapshot = playlist.snapshot
        playlist.add("여름")
        assertEquals(2, live.size)
        assertEquals(1, snapshot.size)
    }

    @Test
    fun creatingCollections() {
        assertEquals(3, primes.size)
        assertEquals(2_000, prices["배"])
        assertEquals(emptyList(), find(null))
        assertEquals(listOf("사과"), find("사"))
        assertEquals(listOf("홈", "검색", "내 정보", "알림"), menu(true, listOf("알림")))
        assertEquals("서울 2층", address("서울", null, "2층"))
        assertEquals(listOf(0, 1, 4, 9, 16), squares)
        assertEquals(listOf(listOf('X', '.', '.'), listOf('X', '.', '.')), sharedRow())
        assertEquals(listOf("가", "급한 손님", "나", "다"), lineUp())
    }

    @Test
    fun iterators() {
        assertEquals("가나", spellFor(listOf("가", "나")))
        assertEquals("가나", spellIterator(listOf("가", "나")))
        assertEquals(listOf(3, 2, 1), Countdown(3).toList())
        assertEquals(6, Countdown(3).sum())
        assertFailsWith<NoSuchElementException> { Countdown(0).iterator().next() }
        val days = buildList { for (day in Week(listOf("월", "화"))) add(day) }
        assertEquals(listOf("월", "화"), days)
        assertEquals(listOf(false, true), oneWay())
        assertEquals(listOf(1, 3), mutableListOf(1, 2, 3, 4).also(::removeByIterator))
        assertEquals(listOf(1, 3), mutableListOf(1, 2, 3, 4).also(::removeAllEven))
        assertEquals(listOf("1. 가", "2. 나"), numbered(listOf("가", "나")))
    }

    @Test
    fun transformations() {
        assertEquals(listOf("별 헤는 밤", "코틀린 첫걸음", "서시"), titles)
        assertEquals("1. 별 헤는 밤", labels.first())
        assertEquals(listOf(listOf("시", "고전"), listOf("개발"), listOf("시")), nestedTags)
        assertEquals(listOf("시", "고전", "개발", "시"), allTags)
        assertEquals(allTags, sameTags)
        assertEquals(listOf(1, 3), numbersOnly)
        assertEquals(8_000, byTitle["서시"]?.price)
        assertEquals(2, titleLengths["서시"])
        assertEquals(mapOf("윤동주" to "서시", "김코" to "코틀린 첫걸음"), lastByAuthor)
        assertEquals(listOf("가" to 1, "나" to 2), seats)
        assertEquals(listOf(4, 1, 7), gaps)
        assertEquals(listOf("가", "나") to listOf(1, 2), unzipped)
        assertEquals("[별 헤는 밤, 코틀린 첫걸음, 그 외]", receipt)
    }

    @Test
    fun filtering() {
        assertEquals(listOf("별 헤는 밤", "서시"), cheap.map { it.title })
        assertEquals(listOf("코틀린 첫걸음"), notPoems.map { it.title })
        assertEquals(listOf("둘", "넷"), strings)
        assertEquals(4, present.size)
        assertEquals(listOf(90, 60) to listOf(30), split(listOf(90, 30, 60)))
        assertEquals("만점 있음 true, 모두 통과 false, 0점 없음 true", checks(listOf(100, 40)))
        assertEquals("만점 있음 false, 모두 통과 true, 0점 없음 true", checks(emptyList()))
        assertEquals(listOf(1, 5), stopsEarly())
        assertFalse(canShip(emptyList()))
        assertTrue(canShip(books))
        assertEquals(listOf(3, 4) to listOf(4), inPlace())
    }

    @Test
    fun grouping() {
        assertEquals(listOf("별 헤는 밤", "서시"), byAuthor["윤동주"]?.map { it.title })
        assertEquals(mapOf("윤동주" to listOf("별 헤는 밤", "서시"), "김코" to listOf("코틀린 첫걸음")), titlesByAuthor)
        assertEquals(mapOf("윤동주" to 2, "김코" to 1), countByAuthor)
        assertEquals(mapOf("윤동주" to 17_000, "김코" to 28_000), spentByAuthor)
        assertEquals(45_000, totalPrice)
        assertEquals("코틀린 첫걸음", dearest?.title)
        assertEquals(28_000, highestPrice)
        assertTrue(noAverage.isNaN())
        assertEquals(listOf(0, 2, 6, 12), foldSteps(listOf(1, 2, 3)))
        assertEquals(12 to 11, folded to reduced)
        assertEquals(Balance(150, 30), balance(listOf(100, -30, 50)))
        assertEquals(listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7)), pages)
        assertEquals(listOf(30.0, 40.0), movingAverages)
        assertEquals(listOf(listOf(1, 2, 3), listOf(3, 4, 5), listOf(5)), lastWindow)
    }

    @Test
    fun ordering() {
        assertEquals(listOf("서시", "별 헤는 밤", "코틀린 첫걸음"), byPrice)
        assertEquals(byPrice.reversed(), byPriceDown)
        assertEquals(listOf("코틀린 첫걸음", "별 헤는 밤", "서시"), ordered)
        assertEquals(listOf("가1", "가2", "나2", "나1"), stableSort())
        assertEquals(listOf(90, 70, null), scoresDown)
        assertEquals("[1, 2, 3] [3, 1, 2] [1, 2, 3]", inPlaceOrCopy())
        assertEquals(listOf(2, 1) to listOf(3, 2, 1), reversedView())
        assertEquals("별 헤는 밤", firstPoem?.title)
        assertNull(fourth)
        assertEquals("9번은 없음", fallback)
        assertEquals("코틀린 첫걸음", onlyCode?.title)
        assertNull(severalPoems)
        assertEquals(
            listOf(listOf(1, 3), listOf(5, 2, 4), listOf(2, 4), listOf(1, 3), listOf(5, 2, 4), listOf(3, 5, 2)),
            parts(listOf(1, 3, 5, 2, 4)),
        )
        assertEquals("1번에 있음", findPlace(listOf(1, 3, 5), 3))
        assertEquals("2번에 넣으면 됨", findPlace(listOf(1, 3, 5), 4))
        assertTrue(listOf(1, 3, 5).isSorted())
    }

    @Test
    fun mapsAndSets() {
        assertEquals(listOf(3, null, -1, true), lookUp())
        assertFailsWith<NoSuchElementException> { stock.getValue("치즈") }
        assertEquals(setOf("우유"), soldOut)
        assertEquals(mapOf("빵" to 6, "우유" to 0), doubled)
        assertEquals(mapOf("우유" to 10), restocked)
        assertEquals(listOf("빵 3", "우유 0"), lines)
        val index = Index().apply { add("봄", 1); add("봄", 4) }
        assertEquals(listOf(1, 4), index.pagesOf("봄"))
        assertEquals(emptyList(), index.pagesOf("겨울"))
        assertEquals(listOf(true, null, 5, 5), nullValue())
        assertEquals(listOf(setOf("시", "소설", "개발", "역사"), setOf("개발"), setOf("시", "소설")), setOperations())
        assertEquals(listOf("시", "고전", "개발"), distinctTags)
        assertEquals(listOf("별 헤는 밤", "코틀린 첫걸음"), oneBookPerAuthor.map { it.title })
        assertEquals(1 to 2, hashKeys())
        assertEquals(listOf(false, false, true), lostKey())
    }

    @Test
    fun sequencesWorkOneByOne() {
        val byList = mutableListOf<String>()
        assertEquals(listOf(4, 6), listOrder(byList))
        assertEquals(
            listOf("두 배 1", "두 배 2", "두 배 3", "두 배 4", "고르기 2", "고르기 4", "고르기 6", "고르기 8"),
            byList,
        )
        val bySequence = mutableListOf<String>()
        assertEquals(listOf(4, 6), sequenceOrder(bySequence))
        assertEquals(listOf("두 배 1", "고르기 2", "두 배 2", "고르기 4", "두 배 3", "고르기 6"), bySequence)
    }

    @Test
    fun sequencesAreLazy() {
        val log = mutableListOf<String>()
        val numbers = nothingYet(log)
        assertEquals(emptyList(), log)
        assertEquals(10, numbers.first())
        assertEquals(listOf("계산 1"), log)
        assertEquals(listOf(1, 2, 4, 8, 16), powersOfTwo(20))
        assertEquals(listOf(5, 0, 3), digits(305))
        assertEquals(listOf(0, 1, 1, 2, 3, 5, 8), fibonacci().take(7).toList())
        assertEquals(listOf("만들기만 함", "첫 줄", "받음 1", "1과 2 사이", "받음 2"), builderOrder())
        val sorted = mutableListOf<String>()
        assertEquals(1, sortedNeedsAll(sorted))
        assertEquals(listOf("꺼냄 3", "꺼냄 1", "꺼냄 2", "보냄 1"), sorted)
        assertEquals(6, computedTwice())
    }

    @Test
    fun sequenceChoice() {
        val byList = Calls()
        val bySequence = Calls()
        val numbers = (1..1_000).toList()
        assertEquals(21, firstMatchByList(numbers, byList))
        assertEquals(21, firstMatchBySequence(numbers, bySequence))
        assertEquals(1_000 to 7, byList.transform to byList.check)
        assertEquals(7 to 7, bySequence.transform to bySequence.check)
        assertEquals(listOf(3, 6), oneStep(listOf(1, 2)))
        assertEquals(lengthsInTwoSteps(listOf(" 가", "나다 ")), lengthsInOneStep(listOf(" 가", "나다 ")))
        val source = mutableListOf(1, -1)
        val report = Report(source)
        val lazy = report.lazyRows()
        val ready = report.rows()
        source += 5
        assertEquals(listOf(1, 5) to listOf(1), lazy.toList() to ready)
    }

    @Test
    fun arrays() {
        assertEquals("0, 7, 0", fill())
        assertEquals(listOf(0, 0, 0), seatsArray.toList())
        assertEquals(listOf(0, 2, 4, 6), evens.toList())
        assertEquals("가", names.first())
        assertEquals(listOf(false, true, true), compareArrays())
        assertEquals("[[0, 1, 2], [3, 4, 5]]", nestedArrays())
        assertEquals("바람개비", spread())
        assertNull(longest())
        assertEquals("[1, 2, 3] [3, 1, 2, 0, 0] [1, 2]", grow())
        val (list, array) = convert()
        assertEquals(list, array.toList())
        assertEquals(RawPacket(byteArrayOf(1)), RawPacket(byteArrayOf(1)))
        assertEquals(Packet(listOf(1)), Packet(listOf(1)))
    }

    @Test
    fun text() {
        assertEquals("크기" to 3, parseLine(" 크기 = 3 "))
        assertNull(parseLine("크기"))
        assertEquals("가 / 나 / 다", tidy(" 가, 나,, 다 "))
        assertEquals("빵.....  1500", row("빵", 1_500))
        assertEquals("[영수증]\n빵.....  1500\n우유....  2000\n합계 3500", table(listOf("빵" to 1_500, "우유" to 2_000)))
        val text = "집 010-1234-5678, 일 010-9999-0000"
        assertEquals(listOf("1234", "9999"), middleNumbers(text))
        assertEquals("집 010-****-5678, 일 010-****-0000", hidePhones(text))
        assertEquals(listOf(false, true, true), listOf(isPhone(text), hasPhone(text), isPhone("010-1234-5678")))
        assertEquals("2026년 3월", readMonth("날짜 2026-03"))
        assertEquals("2026", readYear("날짜 2026-03"))
        assertNull(readMonth("없음"))
        assertEquals(listOf("1", "2") to listOf("", "", "", ""), splitByDot("1.2"))
        assertEquals(2, thumbsUp)
        assertEquals("가나", firstTwo)
    }

    @Test
    fun review() {
        assertEquals(listOf("고르기 1", "바꾸기 1", "고르기 2", "고르기 3", "바꾸기 3"), quizOrder())
        assertEquals(listOf(4, 3, 3), quizView())
        val text = """
            # 물건, 개수, 값
            빵, 2, 1500
            우유, 1, 2000

            빵, 1, 1500
            치즈, 둘, 3000
        """.trimIndent()
        assertEquals("1. 빵 4500\n2. 우유 2000\n합계 6500", report(readSales(text)))
    }
}
