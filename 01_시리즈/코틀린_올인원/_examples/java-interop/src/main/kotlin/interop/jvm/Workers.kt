// 노트: 40-09_jvmTarget과_툴체인
package interop.jvm

// region worker
fun startWorker(work: () -> Unit): Thread = Thread.ofVirtual().start(work)
// endregion

// region runtime
fun javaVersion(): Int = Runtime.version().feature()

fun classFileVersion(type: Class<*>): Int {
    val path = "/" + type.name.replace('.', '/') + ".class"
    val bytes = type.getResourceAsStream(path)!!.use { it.readNBytes(8) }
    return bytes[6].toUByte().toInt() * 256 + bytes[7].toUByte().toInt()
}
// endregion
