package cafe

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

/** kapt가 만든 자바 스텁에서 코틀린에만 있는 정보가 사라지는 것을 확인한다. */
class StubTest {
    private val stub = File("build/tmp/kapt3/stubs/main/cafe/Order.java").readText().substringAfter("public final class")

    @Test
    fun kotlinOnlyDetailsAreGone() {
        assertContains(stub, "java.util.List<java.lang.Integer> getSizes()")
        assertFalse("getTotal" in stub)
        assertContains(stub, "void printTickets(int copies)")
        assertFalse("2" in stub.substringAfter("printTickets"))
    }
}
