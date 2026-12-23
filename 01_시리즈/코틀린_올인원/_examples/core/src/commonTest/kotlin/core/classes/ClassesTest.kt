package core.classes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassesTest {
    @Test
    fun classesAndConstructors() {
        assertEquals(listOf(180, 200), twoCups())
        assertEquals("안녕, 다온!", Greeting(" 다온 ").text)
        assertEquals('A', Ticket("A12", 9_000).row)
        assertEquals("값은 0 이상이어야 해요: -1", assertFailsWith<IllegalArgumentException> { Ticket("A12", -1) }.message)
        assertEquals(36.5, Temperature("36.5도").celsius)
        assertEquals(listOf(3, 14), listOf(Period.ofDays(3).days, Period.ofWeeks(2).days))
        val account = Account(1_000)
        assertEquals(listOf(true, false), listOf(account.withdraw(400), account.withdraw(700)))
        assertEquals(600, account.balance)
    }

    @Test
    fun initializationOrder() {
        val log = mutableListOf<String>()
        Recipe(log)
        assertEquals(listOf("title", "init 1: [이름 없음]", "steps", "init 2: 3", "부 생성자 본문"), log)
        assertEquals("화면: 다온 님", SafeProfile("다온").show())
        assertEquals("변이 4개", Square().summary)
    }

    @Test
    fun visibility() {
        val vault = Vault("열려라")
        assertEquals(listOf(false, true), listOf(vault.open("참깨"), vault.open("열려라")))
        assertEquals(listOf<Any>(2, "열림"), listOf<Any>(vault.openCount, vault.lastResult))
        assertTrue(vault.sameSecretAs(Vault("열려라")))
        assertEquals("열**", HintVault("열려라").showHint())
        assertEquals("아주아주긴이름을가진…", displayName(" 아주아주긴이름을가진사람 "))
        val playlist = Playlist().apply { add("봄") }
        val before = playlist.titles
        playlist.add("여름")
        assertEquals(listOf(listOf("봄"), listOf("봄", "여름")), listOf(before, playlist.titles))
    }

    @Test
    fun inheritance() {
        assertEquals(listOf("바둑이: 멍멍", "콩이: ...낑", "누구: ..."), chorus())
        assertEquals("# 판매\n- 라테 3", SalesReport(mapOf("라테" to 3)).render())
        assertEquals("걷는다, 헤엄친다", Duck().move())
        val counting = CountingBasket().apply { addAll(listOf("사과", "배")) }
        assertEquals(listOf(4, 2), listOf(counting.added, counting.size))
        assertEquals(2, CountedBasket().apply { addAll(listOf("사과", "배")) }.added)
    }

    @Test
    fun interfaces() {
        val people = listOf("a@x.com", "전화번호", "b@x.com")
        assertEquals("메일 2명", remind(EmailSender(), people))
        assertEquals("가짜 3명", remind(FakeSender(succeed = true), people))
        assertEquals("엄다온", Person("다온", "엄").fullName)
        assertEquals("내일 비가", preview(Memo().apply { write("내일 비가 온대요") }))
    }

    @Test
    fun dataClasses() {
        assertEquals(
            listOf("Book(title=코틀린, pages=300)", true, false, 1, Book("코틀린", 320), "코틀린 300"),
            generated(),
        )
        assertEquals(listOf<Any>(true, "Photo(file=a.png)", 0), bodyProperty())
        assertEquals(List(2) { listOf("다온", "하람") }, shallowCopy())
        assertEquals(1, brokenKey().size)
        assertEquals("Email(value=a@b.com)", Email.of(" A@b.com ").toString())
        assertNull(Email.of("주소 아님"))
        assertFailsWith<IllegalArgumentException> { Order("라테", 1).copy(count = 0) }
        assertEquals("Login(user=다온, password=***)", Login("다온", "1234").toString())
    }

    @Test
    fun enums() {
        assertEquals("배달원 부르기", nextStep(OrderStatus.COOKING))
        assertEquals(listOf(listOf("접수", "조리 중", "배달 완료"), "COOKING", 1, "조리 중", null, true), entriesAndLookup())
        assertFailsWith<IllegalArgumentException> { OrderStatus.valueOf("LOST") }
        assertEquals(listOf(3_000, 1_500, 2_000), Discount.entries.map { it.apply(3_000) })
        assertEquals(listOf(Grade.VIP, null), listOf(Grade.fromCode("V"), Grade.fromCode("X")))
    }

    @Test
    fun sealedHierarchies() {
        val payments = listOf(Payment.Card("1234567890", 3), Payment.Card("1111", 1), Payment.Transfer("한빛"), Payment.Cash)
        assertEquals(listOf("카드 7890, 3개월", "카드 1111, 1개월", "한빛 이체", "현금"), payments.map(::receipt))
        assertEquals(listOf(1_500, 0, 100, 0), payments.map(::fee))
        assertEquals(
            listOf("불러오는 중", "비어 있어요", "라테", "실패: 연결 끊김"),
            listOf(ScreenState.Loading, ScreenState.Loaded(emptyList()), ScreenState.Loaded(listOf("라테")), ScreenState.Failed("연결 끊김")).map(::render),
        )
        assertEquals(listOf(true, true, false), listOf(AppError.Timeout, AppError.Server(500), AppError.Invalid("이름")).map(::canRetry))
    }

    @Test
    fun objects() {
        val first = ReceiptNumbers.next()
        assertEquals(first + 1, ReceiptNumbers.next())
        assertEquals(listOf("시작", "Catalog 준비", "메뉴 2", "다시 라테"), firstAccess())
        val one = User.create("아주아주긴이름을가진사람")
        assertEquals(User.MAX_NAME, one.name.length)
        assertEquals(one.id + 1, User.create("하람").id)
        assertEquals(listOf(0xff0000, 0x0000ff), companionAsValue())
        assertEquals(listOf("1번째 클릭 10", "2번째 클릭 20"), objectExpression())
        assertEquals(12, localShape())
        assertEquals("End", End.toString())
    }

    @Test
    fun nestedAndInner() {
        assertEquals(9_500, Bill(1, listOf(Bill.Line("라테", 4_500), Bill.Line("모카", 5_000))).total)
        val cursor = Shelf("소설").add("봄").add("여름").Cursor()
        assertEquals(listOf("소설: 봄", "소설: 여름", null), List(3) { cursor.next() })
        assertEquals(listOf("안", "안", "밖"), Outer("밖").Inner("안").names())
        assertEquals(listOf(3, 3), Page("abc").let { listOf(it.Heavy().length, it.light().length) })
    }

    @Test
    fun valueClasses() {
        assertEquals("7번 회원의 31번 주문", cancel(UserId(7), OrderId(31)))
        assertEquals("100%", (Percent(70) + Percent(50)).toString())
        assertEquals(1_500, Percent(15).of(10_000))
        assertFailsWith<IllegalArgumentException> { Percent(120) }
        assertEquals(listOf(true, true, false), valueEquality())
        assertEquals(listOf(7, 7, 7), boxingPlaces())
    }

    @Test
    fun review() {
        val log = mutableListOf<String>()
        Child(log)
        assertEquals(listOf("기본 인자", "부모 init", "자식 프로퍼티", "자식 init"), log)
        assertEquals(listOf(false, true, false, true), quizEquality())
        assertEquals("자식", Derived1().call())
        val library = Library.sample()
        val results = listOf(
            library.loan(Isbn("111"), "다온", MemberGrade.GOLD),
            library.loan(Isbn("111"), "하람", MemberGrade.BASIC),
            library.loan(Isbn("999"), "하람", MemberGrade.BASIC),
        )
        assertEquals(listOf("코틀린, 14일 동안", "다온 님이 빌려 갔어요", "없는 책이에요"), results.map(::message))
    }
}
