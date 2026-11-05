// 노트: [[11-04_스마트_캐스트]] (01_시리즈/코틀린_올인원/11_null_안전성/)
// 이 파일의 // region … // endregion 영역이 본문 코드 블록의 원본입니다. (ADR-0002)
package core.nullsafety

// region null-check
fun lengthOrZero(text: String?): Int {
    if (text != null) {
        return text.length      // 이 블록 안에서 text는 String으로 취급된다
    }
    return 0                    // 여기에는 text가 null일 때만 온다
}
// endregion

// region early-return
fun shout(text: String?): String {
    if (text == null) return "(없음)"
    return text.uppercase()     // null이면 위에서 이미 빠져나갔다
}
// endregion

// region when-is
fun describe(value: Any?): String = when (value) {
    null -> "값 없음"
    is String -> "글자 ${value.length}개"     // value: String
    is Int -> "정수, 두 배는 ${value * 2}"    // value: Int
    else -> "그 밖의 값: $value"
}
// endregion

// region logical
fun isLongWord(value: Any?): Boolean =
    value is String && value.length > 5      // && 오른쪽에서 value: String
// endregion

// region boolean-variable
fun lengthIfText(value: Any): Int {
    val isText = value is String             // 검사 결과를 변수에 담아도
    if (isText) {
        return value.length                  // 컴파일러가 기억한다 (K2, 2.0.0부터)
    }
    return -1
}
// endregion

// region profile
class Profile(var nickname: String?)         // 누구나 바꿀 수 있는 var 프로퍼티
// endregion

// region local-copy
fun greeting(profile: Profile): String {
    val nickname = profile.nickname          // 지역 val로 한 번만 읽어 둔다
    return if (nickname != null) {
        "안녕하세요, ${nickname.uppercase()}님"   // nickname: String
    } else {
        "안녕하세요"
    }
}
// endregion

// region elvis-return
fun greetingOrNull(profile: Profile): String? {
    val nickname = profile.nickname ?: return null
    return "안녕하세요, ${nickname}님"           // ?: return 뒤에서 nickname: String
}
// endregion

// region contracts
fun firstCharOrBlank(text: String?): Char {
    if (text.isNullOrEmpty()) return ' '     // 표준 함수가 "false면 null이 아니다"라는 계약을 선언한다
    return text[0]                           // 그래서 여기서 text: String
}

fun requireName(name: String?): String {
    require(name != null) { "이름이 필요합니다" }
    return name.trim()                        // require 뒤에서 name: String
}
// endregion

// region alias
fun lengthViaAlias(value: Any): Int {
    val same = value                         // 같은 값을 가리키는 val
    if (value is String) {
        return same.length                   // value를 검사했지만 same도 String으로 취급된다
    }
    return 0
}
// endregion

// region local-var
fun lengthAfterTrim(raw: String?): Int {
    var text = raw                           // 지역 var도
    if (text != null) {
        text = text.trim()                   // 검사 뒤 String을 다시 넣으면
        return text.length                   // 여전히 String으로 취급된다
    }
    return 0
}
// endregion
