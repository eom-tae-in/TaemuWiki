package ops

// region memo
fun <T : String?> lengthIfSame(memo: String?, other: T): Int =
    if (memo == other) memo.length else 0
// endregion

// region fixed
fun lengthIfSameFixed(memo: String?, other: String?): Int =
    if (memo != null && memo == other) memo.length else 0
// endregion
