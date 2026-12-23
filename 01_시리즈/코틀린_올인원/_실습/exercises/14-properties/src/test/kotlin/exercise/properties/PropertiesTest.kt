package exercise.properties

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PropertiesTest {
    @Test
    fun thermometerKeepsOneValue() {
        val thermometer = Thermometer()
        thermometer.celsius = 100
        assertEquals(212, thermometer.fahrenheit)
        thermometer.fahrenheit = 50
        assertEquals(10, thermometer.celsius)
        assertFailsWith<IllegalArgumentException> { thermometer.celsius = -274 }
        assertEquals(10, thermometer.celsius)
        assertEquals(listOf("celsius"), Thermometer::class.java.declaredFields.map { it.name })
    }

    @Test
    fun entriesAreReadOnlyOutside() {
        val log = EventLog()
        val entries = log.entries
        log.add("시작")
        log.add("끝")
        assertEquals(listOf("시작", "끝"), entries)
        assertEquals(1, EventLog::class.java.declaredFields.size)
        assertEquals(List::class.java, EventLog::class.java.getMethod("getEntries").returnType)
    }

    @Test
    fun vectorsUseOperators() {
        assertEquals(Vec(4, 6), Vec(1, 2) + Vec(3, 4))
        assertEquals(Vec(7, 10), Vec(1, 2) + Vec(3, 4) * 2)
        assertEquals(Vec(-1, 2), -Vec(1, -2))
        assertEquals(listOf(5, 9), listOf(Vec(5, 9)[0], Vec(5, 9)[1]))
        assertFailsWith<IndexOutOfBoundsException> { Vec(5, 9)[2] }
    }

    @Test
    fun labelPutsEachValueInItsPlace() {
        assertEquals("302호 · 다온 · 2박", label(Booking("다온", "302호", 2)))
    }

    @Test
    fun catalogAsksOnlyOnce() {
        val asked = mutableListOf<Int>()
        val books = object : Catalog {
            override fun find(id: Int): String? {
                asked += id
                return if (id == 1) "어린 왕자" else null
            }
            override fun titles(): List<String> = listOf("어린 왕자")
            override fun size(): Int = 1
        }
        val cached: Catalog = CachedCatalog(books)
        assertEquals(listOf("어린 왕자", "어린 왕자"), listOf(cached.find(1), cached.find(1)))
        assertNull(cached.find(2))
        assertNull(cached.find(2))
        assertEquals(listOf(1, 2), asked)
        assertEquals(listOf("어린 왕자") to 1, cached.titles() to cached.size())
    }

    @Test
    fun clampedValuesStayInRange() {
        val mixer = Mixer()
        assertEquals(50 to 12, mixer.volume to mixer.pitch)
        mixer.volume = 130
        mixer.pitch = -40
        assertEquals(100 to -12, mixer.volume to mixer.pitch)
        assertEquals(50, Mixer().volume)
    }

    @Test
    fun dashboardLoadsOnce() {
        var loads = 0
        val dashboard = Dashboard("다온") {
            loads++
            listOf(3, 4)
        }
        assertEquals(0, loads)
        assertEquals(listOf(7, 7), listOf(dashboard.total, dashboard.sales.sum()))
        assertEquals(1, loads)
        dashboard.name = "하람"
        assertEquals("하람 의 매출", dashboard.title)
    }
}
