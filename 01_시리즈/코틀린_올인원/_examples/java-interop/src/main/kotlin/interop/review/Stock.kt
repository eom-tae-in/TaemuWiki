// 노트: 40-99_Kotlin_JVM과_자바_상호운용_복습
package interop.review

import java.io.IOException

// region stock
class Stock(private val old: OldStock) {
    fun countOf(menu: String): Int = old.find(menu) ?: 0

    @JvmOverloads
    fun runningOut(low: Int = 0): List<String> = old.menus().filter { countOf(it) <= low }.sorted()
    // endregion

    // region load
    companion object {
        const val MAX = 99

        @JvmStatic
        @Throws(IOException::class)
        fun load(lines: List<String>): Stock {
            val old = OldStock()
            for (line in lines) {
                val count = line.substringAfter(' ').toIntOrNull() ?: throw IOException("못 읽은 줄: $line")
                old.put(line.substringBefore(' '), count.coerceAtMost(MAX))
            }
            return Stock(old)
        }
    }
    // endregion
}
