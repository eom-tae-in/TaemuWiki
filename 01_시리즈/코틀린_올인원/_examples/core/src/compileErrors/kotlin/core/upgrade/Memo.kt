package core.upgrade

// region memo
fun <T : String?> lengthIfSame(memo: String?, other: T): Int =
    if (memo == other) memo.length else 0 // ❌ 컴파일 오류(UNSAFE_CALL)
// endregion
