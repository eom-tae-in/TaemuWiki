// 노트: 62-10. 자바가 준 null이 아침에 들어와 저녁에 터진다.
package cases

import cases.legacy.LegacyMembers

// region morning
class LabelBook(ids: List<Long>) {
    /** 아침 9시에 한 번 채운다 */
    private val addresses: Map<Long, String> =
        ids.associateWith { LegacyMembers.addressOf(it) }

    /** 저녁 6시에 한 장씩 찍는다 */
    fun label(id: Long): String = "[${addresses.getValue(id).take(3)}]"
}
// endregion

// region door
/** 자바와 만나는 문. 이 밖에서는 LegacyMembers를 부르지 않는다 */
object Members {
    fun addressOf(id: Long): String? = LegacyMembers.addressOf(id)
}
// endregion

// region fixed
class SafeLabelBook(ids: List<Long>) {
    private val addresses: Map<Long, String?> =
        ids.associateWith { Members.addressOf(it) }

    /** 주소가 없는 손님. 아침에 알 수 있으니 아침에 묻는다 */
    val missing = addresses.filterValues { it == null }.keys.sorted()

    fun label(id: Long): String =
        "[${addresses[id]?.take(3) ?: "주소 확인"}]"
}
// endregion
