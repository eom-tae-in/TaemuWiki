package cases

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory

// region allocated
private val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean

/** [work]를 하는 동안 이 스레드가 만든 객체의 크기 */
fun allocatedBytes(work: () -> Unit): Long {
    val before = threads.currentThreadAllocatedBytes
    work()
    return threads.currentThreadAllocatedBytes - before
}
// endregion
