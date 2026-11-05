// 01-01 장난감 컴퓨터 모형의 동작 검증 (모든 타깃에서 같은 결과)
package core.foundations.computer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ToyMachineTest {
    @Test
    fun fetchDecodeExecuteStepByStep() {
        val steps = execute(addProgram())
        assertEquals(listOf("LOAD 5", "ADD 6", "STORE 7", "HALT"), steps.map { it.instruction })
        assertEquals(listOf(0, 1, 2, 3), steps.map { it.pc })
        assertEquals(listOf(20, 42, 42, 42), steps.map { it.accumulator })
        // STORE 전에는 7번 칸이 0, STORE 뒤에는 42
        assertEquals(listOf(0, 0, 42, 42), steps.map { it.memory[7] })
    }

    @Test
    fun onlyMemoryChangesStorageStaysTheSame() {
        val (storage, memory) = bootAndRun()
        assertEquals(0, storage[7])
        assertEquals(42, memory[7])
        assertEquals(storage.take(7), memory.take(7))
    }

    @Test
    fun cpuCannotTellDataFromInstructions() {
        val e = assertFailsWith<IllegalStateException> { execute(programWithoutHalt()) }
        assertEquals("알 수 없는 명령어 905 (주소 3)", e.message)
    }

    @Test
    fun quizChangedData() {
        // 확인 문제 1: 5번 칸을 30으로 바꾸면 7번 칸은 52
        val memory = addProgram().also { it[5] = 30 }
        execute(memory)
        assertEquals(52, memory[7])
    }

    @Test
    fun quizStoreTwice() {
        // 확인 문제 2: 3번 칸을 306(STORE 6)으로 바꾸고 4번 칸을 HALT로 두면, 6번 칸도 42가 된다
        val memory = addProgram().also { it[3] = 306 }
        val steps = execute(memory)
        assertEquals(42, memory[6])
        assertEquals(5, steps.size)
        assertTrue(steps.last().instruction == "HALT" && steps.last().pc == 4)
    }
}
