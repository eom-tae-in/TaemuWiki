// 노트: 23-02_companion_블록과_확장
// 컴파일 옵션: -Xcompanion-blocks-and-extensions
package preview.companion.errors

// region no-instance
class Bread(val name: String) {
    companion {
        fun sample() = Bread("식빵")
        fun broken() = name // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
        init { println("준비") } // ❌ 컴파일 오류(ILLEGAL_COMPANION_BLOCK_MEMBER)
    }
}

val itself = Bread.Companion // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
val one = Bread("호밀빵").sample() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
// endregion
