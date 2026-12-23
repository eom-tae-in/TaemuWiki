package exercise.migration

/** 영수증. 만든 뒤에는 바뀌지 않는다 */
class Receipt private constructor(val owner: String, val lines: List<OrderLine>) {
    val total: Int get() = lines.sumOf { it.total }

    /** 메뉴마다 몇 잔인지. 처음 나온 순서를 지킨다 */
    fun countsByMenu(): Map<String, Int> =
        lines.groupingBy { it.menu }.fold(0) { count, line -> count + line.count }

    fun sameOrder(other: Receipt): Boolean = owner == other.owner && lines == other.lines

    fun text(): String {
        val body = countsByMenu().entries.joinToString { (menu, count) -> "$menu ${count}잔" }
        return "$owner: $body, 합계 ${"%,d".format(total)}원"
    }

    companion object {
        @JvmStatic
        fun of(members: MemberBook, memberId: Int, lines: List<OrderLine>): Receipt {
            val name: String? = members.findName(memberId)
            return Receipt(name ?: "손님", lines.toList())
        }
    }
}
