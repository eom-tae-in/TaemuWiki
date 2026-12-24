package tool

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.testing.test
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class SalesTotalTest {
    // region broken
    @Test
    fun aBrokenLineIsToldOnTheOtherChannel() {
        val result = SalesTotal().test("data/tuesday.txt")
        assertEquals("라떼\t9000\n", result.stdout)
        assertEquals("2번째 줄을 못 읽었어요: 홍차 삼천\n", result.stderr)
        assertEquals(2, result.statusCode)
    }
    // endregion

    // region pipe
    @Test
    fun theInstalledToolReadsThePipe() {
        val tool = ProcessBuilder("build/install/sales-total/bin/sales-total")
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .apply { environment()["LC_ALL"] = "C" }   // 예약 작업에서 흔한 설정
            .start()
        tool.outputStream.bufferedWriter().use {
            it.write("라떼 4500\n홍차 삼천\n라떼 4500")
        }

        assertEquals("라떼\t9000\n", tool.inputReader().readText())
        assertEquals(2, tool.waitFor())
    }
    // endregion

    @Test
    fun echoTurnsTabsIntoSpaces() {
        class Echo : CliktCommand("echo") {
            override fun run() = echo("라떼\t9000")
        }
        assertEquals("라떼    9000\n", Echo().test("").stdout)
    }

    @Test
    fun smallMenusCanBeLeftOut() {
        assertEquals("라떼\t22500\n", SalesTotal().test("--at-least 10000 data/monday.txt").stdout)
    }

    @Test
    fun aWrongOptionIsNotRun() {
        val result = SalesTotal().test("--at-least 만원 data/monday.txt")
        assertEquals("", result.stdout)
        assertContains(result.stderr, "--at-least")
        assertEquals(1, result.statusCode)
    }
}
