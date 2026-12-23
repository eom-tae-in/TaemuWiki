// 노트: 16-10_확장_함수의_JVM_컴파일(심화)
@file:JvmName("TextTools")

package interop.compiled

@JvmName("shorten")
fun String.cut(max: Int): String = take(max)
