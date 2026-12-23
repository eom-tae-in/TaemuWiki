// 노트: 09-04_문자열_기초
@file:Suppress("RETURN_VALUE_NOT_USED") // 결과를 버리는 모습을 일부러 보여 주는 예제

package core.basics

// region immutable
fun originalAndLoud(): Pair<String, String> {
    val greeting = "hello"
    val loud = greeting.uppercase()
    return Pair(greeting, loud)
}

fun forgottenResult(): String {
    var name = "  민지 "
    name.trim()
    return name
}

fun keptResult(): String {
    var name = "  민지 "
    name = name.trim()
    return name
}
// endregion

// region templates
class Member(val name: String, val points: Int)

fun memberLine(member: Member): String = "${member.name}님의 점수는 ${member.points}점, 다음 등급까지 ${1_000 - member.points}점"
// endregion

// region escapes
fun escapes(): List<String> = listOf(
    "첫째 줄\n둘째 줄",
    "이름\t점수",
    "그는 \"좋아요\"라고 했어요",
    "가격은 \$5",
    "C:\\notes",
)
// endregion

// region trim-indent
fun invitation(name: String): String = """
    $name 님께

      장소: 2층 회의실
      시간: 오후 3시
    """.trimIndent()
// endregion

// region trim-margin
fun menu(): String = """
    |오늘의 메뉴
    |  - 라테
    |  - 쿠키
    """.trimMargin()
// endregion

// region multi-dollar
fun schema(title: String): String = $$"""
    {
      "$schema": "https://json-schema.org/draft/2020-12/schema",
      "title": "$${title}"
    }
    """.trimIndent()
// endregion

// region build
fun numbered(items: List<String>): String = buildString {
    for ((index, item) in items.withIndex()) {
        if (index > 0) append('\n')
        append(index + 1).append(". ").append(item)
    }
}

fun numberedShort(items: List<String>): String =
    items.withIndex().joinToString("\n") { (index, item) -> "${index + 1}. $item" }
// endregion

// region pieces
fun pieces(): List<String> {
    val date = "2026-12-23"
    return listOf(
        date.substring(0, 4),
        date.substringAfterLast('-'),
        date.split("-").joinToString("/"),
        date.first().toString(),
        date.replace("-", "."),
    )
}
// endregion
