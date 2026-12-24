package cafe

import org.springframework.boot.context.properties.ConfigurationProperties

// region props
@ConfigurationProperties("cafe")
data class CafeProperties(
    val name: String,
    val maxCups: Int = 10,
)
// endregion
