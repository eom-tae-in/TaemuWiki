package exercise.errors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ErrorsTest {
    @Test
    fun percentExplainsItself() {
        assertEquals(35, parsePercent("35"))
        assertEquals(listOf(0, 100), listOf(parsePercent("0"), parsePercent("100")))
        val notNumber = assertFailsWith<IllegalArgumentException> { parsePercent("절반") }
        assertTrue("절반" in notNumber.message.orEmpty())
        assertIs<NumberFormatException>(notNumber.cause)
        assertTrue("101" in assertFailsWith<IllegalArgumentException> { parsePercent("101") }.message.orEmpty())
    }

    @Test
    fun elevatorGuardsItsState() {
        val elevator = Elevator(5)
        elevator.moveTo(3)
        assertEquals(3, elevator.floor)
        assertFailsWith<IllegalArgumentException> { elevator.moveTo(6) }
        assertFailsWith<IllegalArgumentException> { elevator.moveTo(0) }
        elevator.openDoor()
        assertFailsWith<IllegalStateException> { elevator.moveTo(2) }
        assertEquals(3, elevator.floor)
        elevator.closeDoor()
        elevator.moveTo(2)
        assertEquals(2, elevator.floor)
        assertFailsWith<IllegalArgumentException> { Elevator(1) }
    }

    @Test
    fun retryStopsAtFirstSuccess() {
        val attempts = mutableListOf<Int>()
        val value = retry(5) { attempt ->
            attempts += attempt
            if (attempt < 3) throw IllegalStateException("$attempt 번째 실패")
            "됐어요"
        }
        assertEquals("됐어요", value)
        assertEquals(listOf(1, 2, 3), attempts)
    }

    @Test
    fun retryGivesUpWithLastFailure() {
        val error = assertFailsWith<IllegalStateException> { retry(3) { attempt -> error("$attempt 번째 실패") } }
        assertEquals("3 번째 실패", error.message)
        var calls = 0
        assertFailsWith<NotImplementedError> {
            retry<Unit>(3) {
                calls++
                TODO()
            }
        }
        assertEquals(1, calls)
        calls = 0
        assertFailsWith<IllegalArgumentException> { retry(0) { calls++ } }
        assertEquals(0, calls)
    }

    private class Tape(private val lines: List<String>, private val log: MutableList<String>) : LineReader {
        private var position = 0
        init { log += "읽기 열기" }
        override fun next(): String? = lines.getOrNull(position++)
        override fun close() { log += "읽기 닫기" }
    }

    private class Paper(private val log: MutableList<String>) : LineWriter {
        init { log += "쓰기 열기" }
        override fun write(line: String) {
            if (line == "찢어짐") throw IllegalStateException("종이가 찢어졌어요")
            log += line
        }
        override fun close() { log += "쓰기 닫기" }
    }

    @Test
    fun copyingClosesBoth() {
        val log = mutableListOf<String>()
        assertEquals(2, copyLines({ Tape(listOf("가", "나"), log) }, { Paper(log) }))
        assertEquals(listOf("읽기 열기", "쓰기 열기", "가", "나", "쓰기 닫기", "읽기 닫기"), log)
    }

    @Test
    fun copyingClosesEvenOnFailure() {
        val torn = mutableListOf<String>()
        assertFailsWith<IllegalStateException> { copyLines({ Tape(listOf("가", "찢어짐"), torn) }, { Paper(torn) }) }
        assertEquals(listOf("읽기 열기", "쓰기 열기", "가", "쓰기 닫기", "읽기 닫기"), torn)
        val noPaper = mutableListOf<String>()
        assertFailsWith<IllegalArgumentException> {
            copyLines({ Tape(listOf("가"), noPaper) }, { throw IllegalArgumentException("종이가 없어요") })
        }
        assertEquals(listOf("읽기 열기", "읽기 닫기"), noPaper)
    }

    @Test
    fun averageNeverThrows() {
        assertEquals(5.0, averageOf("3, 4, 8").getOrThrow())
        assertIs<NumberFormatException>(averageOf("3, 넷").exceptionOrNull())
        assertTrue(averageOf("  ").isFailure)
    }

    @Test
    fun signUpCollectsEveryProblem() {
        val taken = setOf("다온")
        assertEquals(SignUp.Welcome("가람", 20), signUp(" 가람 ", "20", taken))
        assertEquals(SignUp.NameTaken("다온"), signUp("다온 ", "20", taken))
        assertEquals(SignUp.BadInput(listOf("이름이 비었어요", "나이가 숫자가 아니에요")), signUp(" ", "스물", taken))
        assertEquals(SignUp.BadInput(listOf("14살부터예요")), signUp("다온", "13", taken))
    }

    @Test
    fun lookupHidesOnlyExpectedFailures() {
        assertEquals(MemberLookup.Found("다온"), lookUpMember({ "다온" }, 1))
        assertEquals(MemberLookup.NotFound(9), lookUpMember({ throw NoSuchMemberException(it) }, 9))
        assertEquals(MemberLookup.Unreachable, lookUpMember({ throw ServerDownException() }, 1))
        assertFailsWith<IllegalStateException> { lookUpMember({ error("버그") }, 1) }
    }
}
