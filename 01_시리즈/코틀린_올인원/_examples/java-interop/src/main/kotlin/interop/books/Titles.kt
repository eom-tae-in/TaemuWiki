// 노트: 40-05_자바에서_코틀린_호출하기
package interop.books

// region plain
fun shortTitle(title: String, max: Int = 5, mark: String = "…"): String =
    if (title.length <= max) title else title.take(max) + mark
// endregion
