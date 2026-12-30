package bus

import kotlin.time.Instant

// region rows
fun rowsAt(now: Instant, arrivals: List<Arrival>): List<String> =
    arrivals.filter { it.at >= now }.sortedBy { it.at }.map { arrival ->
        val minutes = (arrival.at - now).inWholeMinutes
        "${arrival.bus} · " + if (minutes == 0L) "곧 도착" else "${minutes}분 뒤"
    }
// endregion
