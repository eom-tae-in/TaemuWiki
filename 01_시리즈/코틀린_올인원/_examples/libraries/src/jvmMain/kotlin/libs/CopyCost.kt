package libs

import com.sun.management.ThreadMXBean
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import java.lang.management.ManagementFactory

// region measure
private val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean

fun allocatedBytes(block: () -> Unit): Long {
    val before = threads.currentThreadAllocatedBytes
    block()
    return threads.currentThreadAllocatedBytes - before
}
// endregion

// region cost
fun bytesForThousandAdds(size: Int): Pair<Long, Long> {
    val plainStart = List(size) { it }
    val sharedStart = plainStart.toPersistentList()
    val copying = allocatedBytes {
        var numbers = plainStart
        repeat(1000) { numbers = numbers + it }
    }
    val sharing = allocatedBytes {
        var numbers = sharedStart
        repeat(1000) { numbers = numbers.adding(it) }
    }
    return copying to sharing
}
// endregion

// region counter-size
fun bytesPerCounter(): Pair<Long, Long> {
    val count = 100_000
    val fields = arrayOfNulls<VisitorCounter>(count)
    val objects = arrayOfNulls<StandardCounter>(count)
    val asField = allocatedBytes { repeat(count) { fields[it] = VisitorCounter() } }
    val asObject = allocatedBytes { repeat(count) { objects[it] = StandardCounter() } }
    return asField / count to asObject / count
}
// endregion

fun main() {
    println("세는 것 하나의 크기: ${bytesPerCounter()}")
    for (size in listOf(10, 1_000, 100_000)) {
        val (copying, sharing) = bytesForThousandAdds(size)
        println("%,7d개: 베끼기 %,13d 바이트, 나눠 쓰기 %,9d 바이트".format(size, copying, sharing))
    }
}
