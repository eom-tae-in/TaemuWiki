package cafe

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant

// region fake
class InMemoryVisits : VisitStore {
    private val visits = mutableMapOf<String, Instant>()

    override fun lastVisit(name: String): Instant? = visits[name]

    override fun record(name: String, at: Instant) {
        visits[name] = at
    }
}
// endregion

private val monday = Instant.parse("2026-12-21T09:00:00Z")

// region contract
abstract class VisitStoreContract {
    abstract val store: VisitStore

    @Test
    fun strangerHasNoVisit() = assertNull(store.lastVisit("가람"))

    @Test
    fun remembersTheExactTime() {
        val visit = monday + 123_456_789.nanoseconds
        store.record("다온", visit)
        assertEquals(visit, store.lastVisit("다온"))
    }

    @Test
    fun secondVisitReplacesTheFirst() {
        store.record("다온", monday)
        store.record("다온", monday + 7.days)
        assertEquals(monday + 7.days, store.lastVisit("다온"))
    }
}
// endregion
