package core.delegation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DelegationTest {
    @Test
    fun properties() {
        assertEquals(12, Rectangle(3, 4).area)
        assertEquals(listOf(30, 15, 59), thermostat())
        assertEquals(listOf("3km", "10km"), storedOrComputed())
        assertEquals(listOf(-5, 0), initializerSkipsSetter())
        assertEquals(3, Playlist(listOf(1, 2, 3)).shuffled().size)
    }

    @Test
    fun constAndTopLevel() {
        assertEquals(1, remaining(2))
        assertEquals("비밀번호는 3번까지 틀릴 수 있어요", LOGIN_GUIDE)
        assertEquals("코틀린 가계부 LEDGER", "$APP_NAME $LOG_TAG")
        assertEquals(listOf("안녕하세요 (1)", "Hello (2)"), listOf(greet("ko"), greet("fr")))
        assertEquals(4_500, priceOf("라테"))
        assertEquals(listOf("버전 7", "Config 준비", "이름 앱"), constDoesNotTouchTheObject())
    }

    @Test
    fun explicitBackingFields() {
        val old = OldCart().apply { add("사과") }
        assertEquals(listOf("사과"), old.items)
        assertEquals(listOf(listOf("사과", "배"), listOf("사과")), sameObject())
        assertEquals(31, Sensor().apply { measure(31) }.reading.current)
    }

    @Test
    fun operators() {
        assertEquals(listOf(Won(5_500), Won(-300), true, Won(200)), wonExamples())
        assertEquals(listOf<Any>('O', '.', true, true), boardExamples())
        assertEquals(listOf(4_500, listOf(3, 2, 1)), invokeAndIterator())
        assertEquals(listOf(Floor(3), Floor(4), true), floors())
        assertEquals(listOf(listOf("가"), listOf("가", "나"), listOf("가", "나")), plusAssign())
    }

    @Test
    fun destructuring() {
        assertEquals("부산 21도", smallestDestructuring())
        assertEquals(listOf("라테 4500", "모카 5000", "라테 4천", "모카 5천", "비 true", "[9, 6] [3]"), places())
        assertEquals("2시간 15분", customComponent())
        assertEquals("성 다온, 이름 엄", orderTrap())
        assertEquals("성 엄, 이름 다온", byName())
        assertEquals("첫째 다온, 둘째 엄", byPosition())
        assertEquals(listOf("component2", "값 2"), skippedComponent())
    }

    @Test
    fun classDelegation() {
        val log = mutableListOf<String>()
        val hand = HandWrittenLogging(MemoryStorage(), log)
        hand.save("a", "1")
        val storage = LoggingStorage(MemoryStorage(), log)
        storage.save("b", "2")
        assertEquals(listOf("저장 a", "저장 b"), log)
        assertEquals(listOf("1", "2", null), listOf(hand.load("a"), storage.load("b"), storage.load("a")))
        assertEquals(listOf(listOf("저장 user.name"), "다온", listOf("user.name")), stacking())
        val counted = CountedList<String>().apply { add("가"); addAll(listOf("나", "다")) }
        assertEquals(listOf(3, 3), listOf(counted.added, counted.size))
        assertEquals(listOf("새 이름", "안녕, 다온"), delegateDoesNotSeeOverride())
    }

    @Test
    fun delegatedProperties() {
        val form = SignUpForm().apply { name = " 다온 "; email = "a@b.com " }
        assertEquals(listOf("다온", "a@b.com"), listOf(form.name, form.email))
        assertEquals(listOf("setValue(score, 10)", "getValue(score)", "점수 10"), tracePlayer())
        assertEquals(listOf("만들었다", "계산", "합계 42", "합계 42"), traceLazy())
        val settings = GameSettings()
        assertEquals(listOf<Any>(2, 3, "TITLE"), listOf<Any>(settings.players, settings.rounds, settings.title))
        val error = assertFailsWith<IllegalArgumentException> { settings.players = 1 }
        assertEquals("players은(는) 2 이상이어야 해요: 1", error.message)
        val log = mutableListOf<String>()
        assertEquals(0, localDelegate(needed = false, log))
        assertEquals(emptyList(), log)
        assertEquals(84, localDelegate(needed = true, log))
        assertEquals(listOf("무거운 계산"), log)
    }

    @Test
    fun standardDelegates() {
        assertEquals(listOf(0, 4, 1), lazyOnce())
        assertEquals(listOf("연결 실패 1", "연결됨 2", "연결됨 2"), lazyRetriesAfterFailure())
        assertEquals(listOf(listOf("level: 5 → 7", "level: 7 → 7"), 3), observableAndVetoable())
        val profile = Profile(mapOf("name" to "다온", "age" to 20))
        assertEquals(listOf<Any>("다온", 20), listOf<Any>(profile.name, profile.age))
        assertFailsWith<NoSuchElementException> { Profile(emptyMap()).name }
        assertEquals(mapOf<String, Any?>("title" to "초안"), Draft().apply { title = "초안" }.values)
        @Suppress("DEPRECATION")
        assertEquals(90, Video().apply { length = 90 }.durationSeconds)
        assertFailsWith<IllegalStateException> { Server().port }
        assertEquals(listOf("안녕, 다온", "안녕, 다온"), lazySnapshot())
    }

    @Test
    fun provideDelegate() {
        val values = mapOf("host" to "localhost")
        val late = LateConfig(values)
        assertEquals("localhost", late.host)
        assertEquals("설정이 없어요: token", assertFailsWith<IllegalStateException> { late.token }.message)
        assertEquals("설정이 없어요: token", assertFailsWith<IllegalStateException> { EarlyConfig(values) }.message)
        assertEquals(listOf("준비 first", "init", "준비 second", "읽기 first", "읽기 second", "합 11"), provideOrder())
        val form = LoginForm()
        assertEquals(listOf("email", "password"), form.fieldNames)
        assertEquals("<email>", form.email)
    }

    @Test
    fun review() {
        assertEquals(listOf(2, 10, 10, 2, 20, 10), quizWhen())
        assertEquals(listOf(1, 12, 12, 11), quizOperators())
        val store = RecordingStore(MapStore())
        val settings = AppSettings(store)
        assertEquals(listOf(14, 5), listOf(settings.fontSize, settings.volume))
        settings.fontSize = 99
        settings.volume = 9
        assertEquals(listOf(30, 9), listOf(settings.fontSize, settings.volume))
        assertTrue(settings.isLoud)
        assertEquals(listOf("fontSize=30", "volume=9"), store.writes)
        assertEquals(30, AppSettings(store).fontSize)
        assertNull(store.read("없는 것"))
    }
}
