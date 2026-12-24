package interop

import interop.jvm.allocatedBytes
import interop.jvm.boxedNumbers
import interop.jvm.classFileVersion
import interop.jvm.greetings
import interop.jvm.javaVersion
import interop.jvm.joinByBuilder
import interop.jvm.joinByPlus
import interop.jvm.primitiveNumbers
import interop.jvm.priceByList
import interop.jvm.priceByLoop
import interop.jvm.priceBySequence
import interop.jvm.readOrders
import interop.jvm.sameGreetings
import interop.jvm.startWorker
import interop.jvm.uniqueCustomers
import interop.jvm.uniqueCustomersFast
import interop.jvm.useAndForget
import interop.jvm.walk
import interop.jvm.writeReport
import interop.jvm.writeReportFast
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JvmDepthTest {
    private fun bytesOf(work: () -> Unit): Long {
        repeat(3) { allocatedBytes(work) }
        return allocatedBytes(work)
    }

    @Test
    fun boxedNumbersTakeMoreRoom() {
        val boxed = bytesOf { boxedNumbers(10_000) }
        val primitive = bytesOf { primitiveNumbers(10_000) }
        assertTrue(boxed > primitive * 4, "boxed=$boxed primitive=$primitive")
    }

    @Test
    fun chainsMakeMoreGarbageThanLoops() {
        val prices = List(10_000) { 3_000 + it }
        assertEquals(priceByLoop(prices), priceByList(prices))
        assertEquals(priceByLoop(prices), priceBySequence(prices))
        val list = bytesOf { priceByList(prices) }
        val loop = bytesOf { priceByLoop(prices) }
        assertTrue(list > 100_000 && loop < 1_000, "list=$list loop=$loop")
    }

    @Test
    fun joiningByPlusMakesMuchMoreGarbage() {
        val words = List(1_000) { "단어" }
        assertEquals(joinByPlus(words), joinByBuilder(words))
        val plus = bytesOf { joinByPlus(words) }
        val builder = bytesOf { joinByBuilder(words) }
        assertTrue(plus > builder * 50, "plus=$plus builder=$builder")
    }

    @Test
    fun capturingLambdasAreNewObjects() {
        val names = List(1_000) { "손님" }
        val capturing = bytesOf { greetings(names) }
        val plain = bytesOf { sameGreetings(names) }
        assertTrue(capturing >= plain + 16_000, "capturing=$capturing plain=$plain")
        assertEquals("안녕 손님", greetings(names).first()())
        assertEquals("안녕", sameGreetings(names).first()())
    }

    @Test
    fun walkAndGarbageAnswers() {
        assertEquals(20, walk(4))
        assertEquals(30_000, useAndForget(3))
    }

    @Test
    fun fastReportSaysTheSame() {
        val orders = readOrders(300) + readOrders(200)
        assertEquals(uniqueCustomers(orders), uniqueCustomersFast(orders))
        assertEquals(writeReport(orders), writeReportFast(orders))
    }

    @Test
    fun classFilesCarryTheTarget() {
        assertEquals(21, javaVersion())
        assertEquals(65, classFileVersion(JvmDepthTest::class.java))
        var virtual = false
        startWorker { virtual = Thread.currentThread().isVirtual }.join()
        assertTrue(virtual)
    }
}
