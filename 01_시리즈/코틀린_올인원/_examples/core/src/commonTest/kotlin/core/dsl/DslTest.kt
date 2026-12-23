package core.dsl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ShoppingTest {
    @Test
    fun threeWaysMakeTheSameList() {
        assertEquals(plainList, weekend)
        assertEquals(plainList, peeled)
        assertEquals(listOf(Item("식빵", 1, "빵집")), bread)
    }

    @Test
    fun ordinaryCodeWorksInsideTheBlock() {
        assertEquals(listOf("물", "간식 1", "간식 2"), party(3).map { it.name })
        assertEquals(listOf("물", "케이크", "간식 1", "간식 2"), party(6).map { it.name })
    }
}

class HtmlTest {
    @Test
    fun textVersionLetsSpecialCharactersThrough() {
        assertEquals("<h1>떡 & <특가></h1><ul><li>김밥</li></ul>", menuText("떡 & <특가>", listOf("김밥")))
    }

    @Test
    fun blockAndHandMakeTheSameTree() {
        assertEquals(byHand().children.map { it.name }, byBlock.children.map { it.name })
        assertEquals(listOf("li", "li"), byBlock.children.map { it.name })
    }

    @Test
    fun builderRendersAndEscapes() {
        assertEquals(
            "<body><h1>떡 &amp; &lt;특가&gt;</h1><ul><li>김밥</li><li>라면</li></ul><a href=\"/map\">오는 길</a></body>",
            menuPage("떡 & <특가>", listOf("김밥", "라면")),
        )
    }

    @Test
    fun outerReceiverLeaksWithoutMarker() {
        assertEquals("<body><ul><li>참치</li></ul><ul><li>김밥</li></ul></body>", leaked())
    }
}

class SheetTest {
    @Test
    fun explicitReceiverStillReachesTheOuterOne() {
        assertEquals(listOf("비가 오면 실내로", "준비물", "  - 우산"), planned)
    }

    @Test
    fun markedFunctionTypeAndPlainLambda() {
        assertEquals(listOf("늦지 않기"), sheet { memo { append("늦지 ").append("않기") } })
        assertEquals(listOf("간식", "  - 귤", "  - 빵"), counted)
    }
}

class RoutesTest {
    @Test
    fun nestedPathsAreJoined() {
        assertEquals("ok", api.handle("GET", "/health"))
        assertEquals("책 목록", api.handle("GET", "/books"))
        assertEquals("책 등록", api.handle("POST", "/books"))
        assertEquals("책 7", api.handle("GET", "/books/7"))
        assertNull(api.handle("DELETE", "/books/7"))
    }

    @Test
    fun mistakesAreNamed() {
        val twice = assertFailsWith<IllegalArgumentException> {
            routes { route("/books") { get { "하나" }; get { "둘" } } }
        }
        assertEquals("같은 경로가 두 번 있어요: GET /books", twice.message)
        val slash = assertFailsWith<IllegalArgumentException> { routes { get("books") { "" } } }
        assertEquals("경로는 /로 시작해요: \"books\"", slash.message)
        assertEquals("경로가 하나도 없어요", assertFailsWith<IllegalArgumentException> { routes { } }.message)
        val typo = routes { get("/books/{id}") { path("bookId") } }
        val missing = assertFailsWith<IllegalArgumentException> { typo.handle("GET", "/books/7") }
        assertEquals("경로에 {bookId}이 없어요. 있는 이름: [id]", missing.message)
    }
}

class ReceiversTest {
    @Test
    fun innerReceiverIsAskedCompletelyFirst() {
        assertEquals(listOf("책상에 붙인 name", "층의 등", "최상위 bell"), order())
    }

    @Test
    fun argumentsDecideWhoAnswers() {
        assertEquals(listOf("책상의 size", "층의 size"), arguments())
    }

    @Test
    fun otherRules() {
        assertEquals("층이 책상을 옮겨요", twoReceivers())
        assertEquals(listOf("지역 name", "층의 이름"), local())
        assertEquals(listOf(true, true, true), Office().run())
    }
}

class DslReviewTest {
    @Test
    fun alarms() {
        assertEquals(listOf(Alarm("07:00", listOf("월", "화"), "출근"), Alarm("09:30", listOf("토"), "알람")), morning)
        assertFailsWith<IllegalArgumentException> { alarms { "07:00" rings { }; "07:00" rings { } } }
    }
}
