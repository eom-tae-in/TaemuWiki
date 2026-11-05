// 01-02 비트·바이트와 숫자 표현 — 같은 비트를 숫자로 읽는 방법
package core.foundations.computer

// region to-binary
/** n의 아래쪽 [bits]개 비트를 0과 1로 보여 준다. 음수도 컴퓨터가 실제로 저장한 비트 그대로 보인다. */
fun toBinary(n: Int, bits: Int = 8): String =
    n.toUInt()                 // 32비트를 부호 없는 수로 읽으면 비트가 그대로 드러난다
        .toString(2)           // 2진수 글자로
        .padStart(32, '0')     // 앞쪽 0을 채워 32자리로
        .takeLast(bits)        // 아래쪽 bits자리만
// endregion

// region place-value
/** 2진수 글자를 자리값(…, 8, 4, 2, 1)으로 더해 부호 없는 정수로 읽는다. */
fun readUnsigned(binary: String): Int {
    var value = 0
    for (digit in binary) {
        value = value * 2 + (digit - '0')   // 한 자리 왼쪽으로 밀고(×2) 새 자리를 더한다
    }
    return value
}
// endregion

// region twos-complement
/** 8비트를 2의 보수로 읽는다. 맨 왼쪽 비트의 자리값이 +128이 아니라 -128이다. */
fun readSigned8(binary: String): Int {
    val unsigned = readUnsigned(binary)
    return if (binary[0] == '1') unsigned - 256 else unsigned
}

/** 2의 보수로 부호를 바꾸는 규칙: 모든 비트를 뒤집고(inv) 1을 더한다. */
fun negateByRule(n: Int): Int = n.inv() + 1
// endregion

// region byte-counter
/** Byte 값에 1씩 더하며 [count]개를 기록한다. Byte 연산은 Int로 계산되므로 결과를 다시 Byte로 바꾼다. */
fun countBytesFrom(start: Byte, count: Int): List<Byte> {
    val result = mutableListOf<Byte>()
    var b = start
    repeat(count) {
        result += b
        b = (b + 1).toByte()   // 127 다음은 128이 아니라 -128
    }
    return result
}
// endregion

// region overflow
fun overflowExamples(): List<Int> = listOf(
    Int.MAX_VALUE + 1,      // -2147483648: 오류 없이 반대쪽 끝으로 넘어간다
    -Int.MIN_VALUE,         // -2147483648: 양수 2147483648은 Int로 나타낼 수 없다
    130.toByte().toInt(),   // -126: 아래쪽 8비트(10000010)만 남는다
)
// endregion

// region float-error
fun floatingPointExamples(): List<Boolean> = listOf(
    0.1 + 0.2 == 0.3,                        // false: 0.1도 0.2도 2진수로 정확히 나타낼 수 없다
    0.5 + 0.25 == 0.75,                      // true: 2의 거듭제곱의 합은 정확히 나타낼 수 있다
    kotlin.math.abs((0.1 + 0.2) - 0.3) < 1e-9, // true: 실수는 허용 오차로 비교한다
)
// endregion

/** 0.1이 메모리에 실제로 저장된 64비트를 16진수로 보여 준다. */
fun bitsOfPointOne(): String = 0.1.toBits().toString(16)
