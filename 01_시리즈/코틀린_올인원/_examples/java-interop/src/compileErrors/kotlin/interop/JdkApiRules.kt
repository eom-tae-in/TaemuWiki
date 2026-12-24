// 노트: 40-09_jvmTarget과_툴체인
// 컴파일 옵션: -Xjdk-release=17
package interop.errors.jdk

// region jdk-release
fun startWorker(work: Runnable): Thread =
    Thread.ofVirtual().start(work) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion
