package libs

import kotlinx.collections.immutable.PersistentList

// region plus
fun addSong(songs: PersistentList<String>): PersistentList<String> =
    songs + "강" // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)
// endregion
