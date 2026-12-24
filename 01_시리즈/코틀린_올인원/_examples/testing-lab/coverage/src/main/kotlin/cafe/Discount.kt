// 노트: 49-08. 한 줄에 갈림길이 여럿인 규칙.
package cafe

// region discount
fun discount(total: Int, member: Boolean): Int = if (member && total >= 30_000) total / 10 else 0
// endregion
