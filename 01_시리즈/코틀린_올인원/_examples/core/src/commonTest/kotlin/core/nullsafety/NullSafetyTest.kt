package core.nullsafety

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private val home = Address("부산")
private val daon = Customer("다온", home)

class NullSafetyTest {
    @Test
    fun magicValueLeaksIntoTheAnswer() {
        assertEquals(14.5, averageWithMagic(listOf("다온", "지우")))
        assertEquals(30.0, averageOfKnown(listOf("다온", "지우")))
        assertEquals(35.0, averageOfKnown(listOf("다온", "하람")))
    }

    @Test
    fun forcedChainFails() {
        assertEquals(2, cityLengthForced(Order(daon)))
        assertFailsWith<NullPointerException> { cityLengthForced(Order(Customer("지우", null))) }
    }

    @Test
    fun describesAfterConstruction() {
        assertEquals("제목: 코틀린", TitleScreen("코틀린").describe())
    }

    @Test
    fun nullableTypes() {
        assertEquals(listOf("K", "?", ""), listOf(initialOf("kim"), initialOf(null), initialOf("")))
        assertEquals(listOf("안녕, 다온", "안녕, 다온", "안녕, 손님"), subtypeDemo())
        assertEquals(listOf<Any?>(2, null, null, null), whereIsTheMark())
        assertEquals(listOf<Any>(true, 0, "null", "이름: null"), nullableReceiver())
        assertEquals(listOf("동의함", "거절함", "아직 묻지 않음"), listOf(true, false, null).map { consentLabel(it) })
        assertEquals(listOf(true, false, false), listOf(true, false, null).map { maySendMail(it) })
    }

    @Test
    fun safeCallsAndElvis() {
        assertEquals("부산", cityLabel(Order(daon)))
        assertEquals("주소 미등록", cityLabel(null))
        assertEquals("주소 미등록", cityLabel(Order(Customer("지우", Address(null)))))
        assertEquals("부산, 다온", shippingLabel(Order(daon)))
        assertEquals("비회원 주문", shippingLabel(Order(null)))
        assertEquals("지우님의 주소가 없어요", assertFailsWith<IllegalStateException> { shippingLabel(Order(Customer("지우", null))) }.message)
        assertEquals(listOf("저장된 값"), evaluationOrder("저장된 값"))
        assertEquals(listOf("불러옴", "새 값"), evaluationOrder(null))
        assertEquals(listOf("메모 작성", "문 앞에 놓아 주세요"), safeAssignment(Order(daon)))
        assertEquals(listOf("주문 없음"), safeAssignment(null))
    }

    @Test
    fun letAndPrecedence() {
        assertEquals(listOf("보냄: 010", "건너뜀"), listOf(sendTo("010"), sendTo(null)))
        assertEquals(listOf("보냄: 010", "번호 없음"), letTrap("010"))
        assertEquals(listOf("번호 없음"), letTrap(null))
        assertEquals(listOf(5, 6), precedence(5))
        assertEquals(listOf(1, 1), precedence(null))
        assertFailsWith<NullPointerException> { lengthForced(null) }
        assertEquals("제목을 입력해야 해요", assertFailsWith<IllegalArgumentException> { lengthRequired(null) }.message)
    }

    @Test
    fun lateInitialization() {
        val player = Player()
        assertEquals("lateinit property song has not been initialized", assertFailsWith<RuntimeException> { player.play() }.message)
        player.choose("kotlin")
        assertEquals("재생: KOTLIN", player.play())

        val recorder = Recorder()
        assertEquals("열린 파일 없음", recorder.close())
        recorder.open("a.txt")
        assertEquals("a.txt 닫음", recorder.close())

        val report = Report(listOf(1, 2, 3))
        assertEquals(0, report.computed)
        assertEquals(listOf(6, 6, 1), listOf(report.total, report.total, report.computed))
        assertEquals(listOf("아직 준비 안 됨", "어두운 테마", "시도 2번"), lazyAfterFailure())
        assertEquals("재생: KOTLIN", EmptyPlayer().choose("kotlin").play())
    }

    @Test
    fun genericsAndNull() {
        assertEquals(listOf<Any?>("가", null), tMayBeNull())
        assertNull(firstOrNone(emptyList<String>()))
        assertEquals(5, definitelyNonNull())
        assertEquals(listOf<Any?>(null, null, true, false), ambiguousMap())
        assertEquals(listOf(8, listOf(1, 3), listOf("제목", "본문"), 0), collections())
        assertEquals(listOf<Any?>(null, null, false, true), ambiguousFirst())
    }

    @Test
    fun nullDesign() {
        val store = MemberStore(listOf(Member(1, "다온"), Member(2, "하람")))
        assertNull(store.find(3))
        assertEquals(emptyList(), store.search("지우"))
        assertEquals("회원 3번이 없어요", assertFailsWith<NoSuchElementException> { store.get(3) }.message)
        assertEquals(listOf(30, null, null, null), listOf("30", "", "서른", "200").map { parseAgeOrNull(it) })
        assertEquals(
            listOf("30살로 저장했어요", "나이를 입력해 주세요", "'서른'은(는) 숫자가 아니에요", "0부터 150 사이로 입력해 주세요"),
            listOf("30", "", "서른", "200").map { ageMessage(parseAge(it)) },
        )
        assertNull(toSignUp(SignUpForm("다온", null, null)))
        assertEquals("다온님, a@b로 안내를 보냈어요", toSignUp(SignUpForm(" 다온 ", "a@b", null))?.let { welcome(it) })
        assertEquals("부산로 보내요 (송장 준비 중)", guide(Delivery.Parcel("부산", null)))
        assertEquals("역 앞 가게에서 찾아가세요", guide(Delivery.Pickup("역 앞 가게")))
    }

    @Test
    fun reviewQuiz() {
        assertEquals(listOf("길이 2", "이름 없음"), listOf(quizChain(Order(daon)), quizChain(Order(null))))
        assertEquals(5, quizTypes(listOf(Memo("장보기", null), Memo("할 일", "청소"), Memo("책", "코틀린"))))
        assertEquals(0, quizTypes(null))
        assertEquals(listOf(1, 2, 1, 3), quizLazy())
        val visits = listOf(
            Visit("초코", "010-1234-5678", "1월 5일"),
            Visit("보리", "모름", "1월 6일"),
            Visit("콩이", null, null),
        )
        assertEquals(Reminder.Send("01012345678", "초코의 다음 진료는 1월 5일이에요"), reminderFor(visits[0]))
        assertEquals(Reminder.Skip("연락처 확인 필요"), reminderFor(visits[1]))
        assertEquals(Reminder.Skip("다음 예약 없음"), reminderFor(visits[2]))
        assertEquals("보냄 1건, 건너뜀 2건", summarize(visits))
        assertEquals("보냄 0건, 건너뜀 0건", summarize(null))
    }
}
