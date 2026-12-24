package cafe

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

// region main-test
/** Main 자리에 가상 시간으로 도는 디스패처를 앉힌다. */
@OptIn(ExperimentalCoroutinesApi::class)
fun mainTest(block: suspend TestScope.() -> Unit) {
    val main = StandardTestDispatcher()
    Dispatchers.setMain(main)
    try {
        runTest(main) { block() }
    } finally {
        Dispatchers.resetMain()
    }
}
// endregion
