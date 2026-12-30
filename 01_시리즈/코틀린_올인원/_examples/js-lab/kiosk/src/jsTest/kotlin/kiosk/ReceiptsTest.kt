package kiosk

import kiosk.printer.Drawer
import kiosk.printer.printReceipt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class ReceiptsTest {
    @Test
    fun callsThePackage() {
        assertEquals("라떼...... 원", narrowReceipt("라떼"))
        assertEquals("케이크................. 원", printReceipt("케이크"))
    }

    @Test
    fun usesItsClass() {
        val before = Drawer.count
        assertEquals(600, drawerOf(500, 100).total)
        assertEquals(before + 1, Drawer.count)
    }

    @Test
    fun dynamicFindsTyposLate() {
        assertEquals(0.1, tipRate())
        assertTrue((misspelled() + 1).isNaN())
        assertFails { noteLength() }
    }
}
