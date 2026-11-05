// 노트 11-04_스마트_캐스트 §11 확인 문제의 코드. 이 파일이 컴파일된다는 것이 정답의 근거다.
package core.nullsafety

// region quiz-1
class Box(val item: String?)                 // 같은 모듈, open이 아닌 val, 기본 getter

fun itemLength(box: Box): Int =
    if (box.item != null) box.item.length else 0
// endregion

// region quiz-2
fun readOnlyCapture(): Int {
    var title: String? = "제목"
    val show = { println(title) }            // 람다가 title을 읽기만 한다
    show()
    if (title != null) {
        return title.length
    }
    return 0
}
// endregion
