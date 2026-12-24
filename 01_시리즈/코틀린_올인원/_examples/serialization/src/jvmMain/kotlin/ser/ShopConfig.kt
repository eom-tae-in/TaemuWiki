// 노트: 36-06_JSON_외_직렬화_형식
@file:OptIn(ExperimentalSerializationApi::class)

package ser

import com.typesafe.config.ConfigFactory
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.hocon.Hocon
import kotlinx.serialization.hocon.decodeFromConfig

// region hocon
@Serializable
data class ShopConfig(val name: String, val port: Int = 8080, val open: Boolean)

fun shopConfigOf(text: String): ShopConfig = Hocon.decodeFromConfig(ConfigFactory.parseString(text))
// endregion
