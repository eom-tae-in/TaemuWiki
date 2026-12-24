// 노트: 56-03_안티패턴_색인
package core.idioms

// region visit
data class Visit(val name: String, val time: String?)
// endregion

// region before
fun lateNamesBefore(visits: List<Visit>): String {
    var result = ""
    visits.forEach { visit ->
        try {
            if (visit.time!!.toInt() > 900) {
                result += visit.name + ","
            }
        } catch (e: Exception) {
        }
    }
    return result
}
// endregion

// region after
data class LateReport(val late: List<String>, val unreadable: List<String>)

fun lateReport(visits: List<Visit>): LateReport {
    val (readable, unreadable) = visits.partition { it.time?.toIntOrNull() != null }
    val late = readable.filter { it.time.orEmpty().toInt() > 900 }
    return LateReport(late.map { it.name }, unreadable.map { it.name })
}
// endregion
