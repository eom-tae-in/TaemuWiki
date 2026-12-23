// 08-02 JDK와 IDE 준비 — .class 파일 앞부분에서 필요한 자바 버전을 읽는다
package core.intro.env

// region class-version
/** `.class` 파일의 7·8번째 바이트에 든 주 버전(major version)을 읽는다. */
fun classFileMajor(bytes: List<Int>): Int {
    require(bytes.take(4) == listOf(0xCA, 0xFE, 0xBA, 0xBE)) { "클래스 파일이 아니에요" }
    return bytes[6] * 256 + bytes[7]
}

/** 주 버전 65는 Java 21이다. 둘의 차이는 44로 일정하다. */
fun requiredJava(major: Int): Int = major - 44

fun canRun(major: Int, installedJava: Int): Boolean = requiredJava(major) <= installedJava
// endregion
