package conc

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime

/** 로그마다 가상 시각을 붙인다. */
@OptIn(ExperimentalCoroutinesApi::class)
private class TimedLog(private val scope: TestScope, private val lines: MutableList<String> = mutableListOf()) :
    MutableList<String> by lines {
    private val start = scope.currentTime
    override fun add(element: String) = lines.add("${scope.currentTime - start} $element")
}

internal suspend fun logOf(block: suspend (MutableList<String>) -> Unit): List<String> =
    mutableListOf<String>().also { block(it) }

internal suspend fun TestScope.timed(block: suspend (MutableList<String>) -> Unit): List<String> =
    TimedLog(this).also { block(it) }.toList()
