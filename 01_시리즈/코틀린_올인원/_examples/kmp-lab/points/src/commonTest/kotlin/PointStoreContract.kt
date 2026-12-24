import kotlin.test.Test
import kotlin.test.assertEquals

// region contract
abstract class PointStoreContract {
    abstract fun open(): PointStore

    @Test
    fun startsEmpty() = assertEquals(0, open().total())

    @Test
    fun addsUp() {
        val store = open()
        store.add(300)
        store.add(150)
        assertEquals(450, store.total())
    }
}
// endregion

// region memory
class MemoryPointStoreTest : PointStoreContract() {
    override fun open() = MemoryPointStore()
}
// endregion
