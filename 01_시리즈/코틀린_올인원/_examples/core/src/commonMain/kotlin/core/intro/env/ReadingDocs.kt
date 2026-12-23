// 08-07 공식 문서 찾아 읽기 — 문서에서 읽은 약속을 작은 코드로 확인한다
package core.intro.env

// region volume
/** 볼륨은 0부터 100까지만. 범위를 벗어나면 가까운 끝값으로 맞춘다. */
fun safeVolume(requested: Int): Int = requested.coerceIn(0, 100)
// endregion

// region pages
fun pages(items: List<String>, perPage: Int): List<List<String>> = items.chunked(perPage)
// endregion
