package cafe

// region fake-test
class InMemoryVisitsTest : VisitStoreContract() {
    override val store = InMemoryVisits()
}
// endregion
