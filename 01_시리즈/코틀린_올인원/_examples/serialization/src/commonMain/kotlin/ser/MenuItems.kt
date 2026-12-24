// 노트: 36-03_직렬화_세부_설정
package ser

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames
import kotlinx.serialization.json.JsonNamingStrategy

// region menu
enum class CupSize { REGULAR, LARGE }

@Serializable
data class MenuItem(
    @SerialName("menu_name") val name: String,
    val price: Int,
    val size: CupSize = CupSize.REGULAR,
    val note: String? = null,
    @Transient val selected: Boolean = false,
)
// endregion

// region from-others
val jsonFromOthers = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
// endregion

// region for-people
val jsonForPeople = Json {
    prettyPrint = true
    encodeDefaults = true
    explicitNulls = false
}
// endregion

// region snake
val snakeCaseJson = Json { namingStrategy = JsonNamingStrategy.SnakeCase }

@Serializable
data class Shift(val staffName: String, val startHour: Int)
// endregion

// region renamed
@Serializable
data class Member(@JsonNames("title", "nick") val name: String)
// endregion

// region version
@Serializable
data class Backup(val owner: String, @EncodeDefault val version: Int = 2)
// endregion
