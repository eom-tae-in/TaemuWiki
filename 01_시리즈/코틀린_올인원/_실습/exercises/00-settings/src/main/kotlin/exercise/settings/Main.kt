// 완성한 라이브러리를 써 보는 프로그램. 고치지 않아도 된다.
package exercise.settings

enum class Mode { DEV, PROD }

object ServerKeys : Schema("server") {
    val host by text(default = "localhost")
    val port by int(default = 8080).rule("1에서 65535 사이여야 해요") { it in 1..65535 }
    val mode by choice<Mode>()
}

object ShopKeys : Schema("shop") {
    val name by text()
    val tables by int().rule("0보다 커야 해요") { it > 0 }
}

val developerDefaults: Layer = layer {
    ServerKeys { mode set Mode.DEV }
    ShopKeys {
        name set "연습 가게"
        tables set 3
    }
}

fun main() {
    val typed = settingsOf(ServerKeys, ShopKeys, layers = listOf(developerDefaults))
    val port: Int = typed[ServerKeys.port]
    println("${typed[ShopKeys.name]}: 탁자 ${typed[ShopKeys.tables]}개, ${port}번 포트, ${typed[ServerKeys.mode]}")

    val fromServer = TextLayer(mapOf("server.port" to "팔천", "server.mode" to "prod", "shop.tabels" to "12", "shop.tables" to "0"))
    try {
        settingsOf(ServerKeys, ShopKeys, layers = listOf(developerDefaults, fromServer))
    } catch (e: SettingsException) {
        println(e.message)
    }
}
