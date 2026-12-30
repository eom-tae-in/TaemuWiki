// 노트: 40-05_자바에서_코틀린_호출하기
// region friendly
@file:JvmName("BookTitles")

package interop.books

@JvmOverloads
fun shorten(title: String, max: Int = 5, mark: String = "…"): String =
    if (title.length <= max) title else title.take(max) + mark
// endregion
