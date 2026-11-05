// 01-03 문자와 인코딩 — 글자를 숫자로, 숫자를 바이트로
package core.foundations.computer

// region code-points
/** 문자열을 유니코드 코드 포인트(글자 번호)의 목록으로 바꾼다. 서로게이트 쌍 두 Char는 코드 포인트 하나다. */
fun codePoints(text: String): List<Int> {
    val result = mutableListOf<Int>()
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
            val low = text[i + 1]
            result += 0x10000 + ((c.code - 0xD800) shl 10) + (low.code - 0xDC00)
            i += 2   // 코드 유닛 두 개가 모여 코드 포인트 하나
        } else {
            result += c.code
            i += 1
        }
    }
    return result
}
// endregion

// region lengths
/** 같은 문자열의 세 가지 "길이": Char 개수, 코드 포인트 개수, UTF-8 바이트 수 */
fun lengths(text: String): List<Int> = listOf(
    text.length,                      // Char(UTF-16 코드 유닛)의 개수
    codePoints(text).size,            // 유니코드 코드 포인트의 개수
    text.encodeToByteArray().size,    // UTF-8로 바꾼 바이트 수
)
// endregion

// region utf8-hex
/** 문자열을 UTF-8로 바꾼 바이트를 16진수로 보여 준다. */
fun utf8Hex(text: String): List<String> =
    text.encodeToByteArray().map { (it.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0') }
// endregion

/** 코드 포인트를 U+XXXX 형식으로 */
fun unicodeName(codePoint: Int): String = "U+" + codePoint.toString(16).uppercase().padStart(4, '0')

// region mojibake
/** UTF-8 바이트를 "바이트 하나 = 글자 하나"(ISO-8859-1) 규칙으로 잘못 읽는다. 글자가 깨지는 원리다. */
fun readAsLatin1(bytes: ByteArray): String =
    bytes.map { Char(it.toInt() and 0xFF) }.joinToString("")

fun mojibakeOfGa(): String = readAsLatin1("가".encodeToByteArray())   // "ê°" + 보이지 않는 글자 하나
// endregion

// region cut-bytes
fun cutInTheMiddle(): String {
    val bytes = "가나".encodeToByteArray()            // 6바이트: EA B0 80 EB 82 98
    return bytes.copyOfRange(0, 4).decodeToString()   // 4바이트에서 자르면 '나'의 첫 바이트만 남는다
}
// endregion

// region composed-vs-decomposed
val composedGa = "가"          // 가: 완성형 한 글자 (U+AC00)
val decomposedGa = "가"  // ᄀ + ᅡ: 첫소리와 가운뎃소리 두 글자. 화면에는 '가'처럼 보인다

fun looksTheSame(): List<Any> = listOf(
    composedGa == decomposedGa,   // false: 코드 포인트가 다르다
    composedGa.length,            // 1
    decomposedGa.length,          // 2
)
// endregion
