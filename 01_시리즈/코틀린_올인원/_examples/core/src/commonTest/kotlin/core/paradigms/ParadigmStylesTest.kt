package core.paradigms

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ParadigmStylesTest {
    @Test
    fun objectsKeepTheirRules() {
        val seats = SeatMap(3)
        assertTrue(seats.reserve(2))
        assertFalse(seats.reserve(2))
        assertEquals(2, seats.left)
        assertEquals(listOf(2), seats.takenSeats())
        assertFailsWith<IllegalArgumentException> { seats.reserve(4) }
    }

    @Test
    fun policyIsReplaceable() {
        assertEquals(10_000, Ticket(10_000, RegularPrice).pay())
        assertEquals(7_000, Ticket(10_000, PercentOff(30)).pay())
        assertEquals("[매출] 합계 300", SalesReport(300).print())
    }

    @Test
    fun wrappingOrderMatters() {
        val outside = mutableListOf<String>()
        assertTrue(logOutside(outside))
        assertEquals(listOf("보냄: 안녕"), outside)
        val inside = mutableListOf<String>()
        assertTrue(logInside(inside))
        assertEquals(listOf("실패: 안녕", "실패: 안녕", "보냄: 안녕"), inside)
    }

    @Test
    fun pureFunctionsRepeat() {
        val machine = TicketMachine()
        assertEquals(listOf("대기 1번", "대기 2번"), listOf(machine.next(), machine.next()))
        assertEquals(listOf("대기 1번", "대기 1번"), listOf(ticketAfter(0), ticketAfter(0)))
        assertEquals("85 점, 좋아요", comment(85))
        assertEquals("60 점, 힘내요", comment(60))
        assertEquals("#코틀린 올", makeTag("  코틀린 올인원 "))
    }

    @Test
    fun foldingState() {
        assertEquals(Walk(1, 2), follow("위위오"))
        assertEquals(listOf(Walk(0, 0), Walk(0, 1), Walk(1, 1)), trail("위오"))
    }

    @Test
    fun coreDecidesShellActs() {
        val members = listOf(Member("다온", 60), Member("가람", 95))
        assertEquals(listOf(Letter("다온", "다온 님, 40일 만이에요")), lettersFor(members, today = 100))
        val sent = mutableListOf<Letter>()
        assertEquals(1, LetterJob({ members }, { 100 }, { sent += it }).run())
        assertEquals("다온", sent.single().to)
        assertEquals(numberLines(listOf("가", "나")), numberLinesPurely(listOf("가", "나")))
    }

    @Test
    fun countingValues() {
        assertEquals(4, allCoffees().toSet().size)
        assertEquals("불러오는 중", showLoose(LooseScreen(loading = true, items = listOf("빵"), error = "끊김")))
        assertEquals("?", showLoose(LooseScreen(loading = false, items = null, error = null)))
    }

    @Test
    fun screensAreExhaustive() {
        assertEquals("불러오는 중", show(Screen.Loading))
        assertEquals("아직 비었어요", show(Screen.Ready(emptyList())))
        assertEquals("빵, 우유", show(Screen.Ready(listOf("빵", "우유"))))
        assertEquals("다시 해 볼게요", show(Screen.Failed("끊김", 1)))
        assertEquals("실패: 끊김", show(Screen.Failed("끊김", 3)))
    }

    @Test
    fun deliveryFollowsEvents() {
        val events = listOf(
            DeliveryEvent.HandedOver(9),
            DeliveryEvent.PickedUp("나리"),
            DeliveryEvent.CancelAsked("마음이 바뀌어서"),
            DeliveryEvent.HandedOver(13),
        )
        val states = events.runningFold<DeliveryEvent, Delivery>(Delivery.Preparing) { state, event -> state.on(event) }
        assertEquals(
            listOf(Delivery.Preparing, Delivery.Preparing, Delivery.OnTheWay("나리"), Delivery.OnTheWay("나리"), Delivery.Arrived("나리", 13)),
            states,
        )
    }

    @Test
    fun formulasNest() {
        val formula = Formula.Product(Formula.Number(2), Formula.Sum(Formula.Number(3), Formula.Number(4)))
        assertEquals(14, formula.value())
        assertEquals("2 * (3 + 4)", formula.text())
    }

    @Test
    fun copiesAreShallow() {
        assertEquals(listOf("서울", "부산"), moved(Profile("다온", "서울", 10)).map { it.city })
        assertEquals(listOf(2, 2), shallowCopy())
        assertEquals(listOf(2, 1), leakThroughConstructor())
        val before = Purchase(1, Customer("다온", Address("서울", "가로")))
        val after = changeStreet(before, "나로")
        assertEquals("가로", before.customer.address.street)
        assertEquals("나로", after.customer.address.street)
        assertNotSame(before.customer, after.customer)
        val renamed = before.copy(id = 2)
        assertSame(before.customer, renamed.customer)
    }

    @Test
    fun persistentChainsShare() {
        assertTrue(sharesTail())
        assertEquals(listOf("가", "나"), Chain.End.plusFront("나").plusFront("가").toList())
        assertEquals(listOf(0, 2, 4), evens(5))
    }

    @Test
    fun mixedCart() {
        val saved = mutableListOf<Int>()
        val cart = ShoppingCart { saved += it.size }
        cart.add(CartLine("빵", 2_000, 2))
        assertEquals(CouponCheck.TooCheap(6_000), cart.checkout(10_000, 1_000))
        cart.add(CartLine("치즈", 7_000, 1))
        assertEquals(CouponCheck.Applied(10_000), cart.checkout(10_000, 1_000))
        assertEquals(listOf(1, 2), saved)
        val lines = listOf(CartLine("빵", 2_000, 2), CartLine("치즈", 7_000, 1))
        assertEquals(overdone(lines), plain(lines))
        assertEquals("나", firstRepeated(listOf("가", "나", "나", "가")))
        assertNull(firstRepeated(listOf("가", "나")))
    }

    @Test
    fun reviewQuiz() {
        assertEquals(listOf(2, 2, 1), quizCopy())
        assertEquals(4_000 to 2_000, quizWrap())
    }

    @Test
    fun reviewParking() {
        val printed = mutableListOf<Receipt>()
        val desk = ParkingDesk(tenMinutesFree) { printed += it }
        desk.handle(ParkingEvent.Entered("가", 0))
        desk.handle(ParkingEvent.Entered("나", 5))
        desk.handle(ParkingEvent.Left("가", 35))
        desk.handle(ParkingEvent.Left("없는 차", 40))
        assertEquals(setOf("나"), desk.carsInside())
        desk.handle(ParkingEvent.Left("나", 15))
        assertEquals(listOf(Receipt("가", 1_500), Receipt("나", 0)), printed)
        assertEquals(emptySet(), desk.carsInside())
    }
}
