// 07-03 코틀린의 설계 철학 — "넣지 않은 것"의 자리를 무엇이 대신하는지 본다
package core.intro

// region explicit-conversion
fun averageSeconds(totalMillis: Long, count: Int): Long {
    val countAsLong: Long = count.toLong()     // 넓히는 변환도 적어야 한다
    return totalMillis / countAsLong / 1_000
}
// endregion

// region no-static
const val MAX_NICKNAME_LENGTH = 10                          // 클래스 밖에 둔 상수

fun isValidNickname(text: String): Boolean =                // 클래스 밖에 둔 함수
    text.isNotBlank() && text.length <= MAX_NICKNAME_LENGTH

class Member private constructor(val nickname: String) {
    companion object {
        fun of(nickname: String): Member? =                 // Member.of("…")로 부른다
            if (isValidNickname(nickname)) Member(nickname) else null
    }
}
// endregion

// region failure-as-value
class ConfigException(message: String) : Exception(message)

/** 실패가 뜻밖의 사고일 때: 예외. 시그니처에는 드러나지 않아서 KDoc에 적는다. @throws ConfigException 설정이 없을 때 */
fun requirePort(settings: Map<String, String>): Int =
    settings["port"]?.toIntOrNull() ?: throw ConfigException("port 설정이 없거나 숫자가 아니에요")

/** 실패가 흔한 결과일 때: 반환 타입으로 드러낸다. */
fun portOrNull(settings: Map<String, String>): Int? =
    settings["port"]?.toIntOrNull()
// endregion
