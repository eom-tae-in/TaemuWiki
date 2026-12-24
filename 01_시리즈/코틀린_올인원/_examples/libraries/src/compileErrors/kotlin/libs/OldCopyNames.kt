package libs

import kotlinx.collections.immutable.persistentListOf

// region old-names
val songs = persistentListOf("바다")
val more = songs.add("산") // ⚠️ 컴파일 경고(DEPRECATION)
val less = more.removeAt(0) // ⚠️ 컴파일 경고(DEPRECATION)
// endregion
