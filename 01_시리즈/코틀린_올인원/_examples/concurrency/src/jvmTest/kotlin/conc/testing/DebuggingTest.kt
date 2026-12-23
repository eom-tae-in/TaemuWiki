@file:OptIn(ExperimentalCoroutinesApi::class)

package conc.testing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.debug.DebugProbes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

// region breakfast
fun CoroutineScope.breakfast(): Job = launch(CoroutineName("아침")) {
    val bread = CompletableDeferred<String>()   // 아무도 완료하지 않아요
    launch(CoroutineName("커피")) { delay(10.milliseconds) }
    launch(CoroutineName("식빵")) { waitFor(bread) }
}

suspend fun waitFor(bread: CompletableDeferred<String>) {
    println("${bread.await()} 나왔어요")
}
// endregion

class DebuggingTest {
    @Test
    fun recoveredTraceNamesTheCaller() = runBlocking<Unit> {
        val failure = assertFailsWith<IllegalStateException> { bakeBread() }
        assertContains(failure.stackTrace.map { it.methodName }, "bakeBread")
        assertContains(assertNotNull(failure.cause).stackTraceToString(), "heatOven")
    }

    /** 스택 트레이스 복구는 라이브러리가 처음 쓰일 때 정해지므로 JVM을 새로 띄운다 */
    private fun traceInNewJvm(vararg options: String): String =
        ProcessBuilder(
            "${System.getProperty("java.home")}/bin/java", *options,
            "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "conc.testing.RecoveryKt",
        ).redirectErrorStream(true).start().inputStream.reader().readText()

    @Test
    fun recoveryComesWithDebugMode() {
        val without = traceInNewJvm()
        val with = traceInNewJvm("-ea")
        println("== 끔\n$without== 켬\n$with")
        assertFalse("bakeBread" in without)
        assertContains(with, "bakeBread")
        assertFalse("bakeBread" in traceInNewJvm("-ea", "-Dkotlinx.coroutines.stacktrace.recovery=false"))
    }

    /** 멈출 틈도 없이 끝나면 복구를 건너뛰므로, 한 번 멈춘 뒤에 던진다 */
    private suspend fun failAfterSuspending(failure: Throwable): Nothing = withContext(Dispatchers.Default) {
        delay(1.milliseconds)
        throw failure
    }

    @Test
    fun exceptionsWithFieldsAreNotCopied() = runBlocking<Unit> {
        assertNull(assertFailsWith<SoldOut> { failAfterSuspending(SoldOut("라떼")) }.cause)
        val copied = assertFailsWith<CopyableSoldOut> { failAfterSuspending(CopyableSoldOut("라떼")) }
        assertContains(assertNotNull(copied.cause).message!!, "라떼")
    }

    // region probes
    @Test
    fun findsTheStuckCoroutine() = DebugProbes.withDebugProbes {
        runBlocking {
            val breakfast = breakfast()
            delay(100.milliseconds)
            println(DebugProbes.jobToString(breakfast))
            breakfast.cancel()
        }
    }
    // endregion

    @Test
    fun treeNamesOnlyTheLiving() = DebugProbes.withDebugProbes {
        runBlocking {
            val breakfast = breakfast()
            delay(100.milliseconds)
            val tree = DebugProbes.jobToString(breakfast)
            assertContains(tree, "식빵")
            assertFalse("커피" in tree)
            breakfast.cancel()
        }
    }

    @Test
    fun dumpsEverything() = DebugProbes.withDebugProbes {
        runBlocking {
            val breakfast = breakfast()
            delay(100.milliseconds)
            DebugProbes.dumpCoroutines()
            breakfast.cancel()
        }
    }

    @Test
    fun timedOutTestPrintsTheDump() {
        DebugProbes.withDebugProbes {
            assertFailsWith<AssertionError> { runTest(timeout = 200.milliseconds) { breakfast() } }
        }
    }
}
