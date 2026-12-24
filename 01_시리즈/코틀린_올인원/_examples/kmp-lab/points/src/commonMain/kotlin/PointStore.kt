// region store
interface PointStore {
    fun add(points: Int)
    fun total(): Int
}

class MemoryPointStore : PointStore {
    private var sum = 0
    override fun add(points: Int) { sum += points }
    override fun total(): Int = sum
}
// endregion
