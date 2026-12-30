package cafe

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// region line
data class Ticket(val number: Int, val menu: String, val orderedAt: Int)

/** 지금 몇 분인지는 플랫폼이 건네고, 늦었는지는 여기서 정한다 */
class Line(private val minuteNow: () -> Int) {
    private val current = MutableStateFlow(emptyList<Ticket>())
    val tickets: StateFlow<List<Ticket>> = current.asStateFlow()

    fun take(number: Int, menu: String) =
        current.update { it + Ticket(number, menu, minuteNow()) }

    fun serve(number: Int) =
        current.update { line -> line.filterNot { it.number == number } }

    fun late(): List<Int> =
        current.value.filter { minuteNow() - it.orderedAt >= 10 }.map { it.number }
}
// endregion
