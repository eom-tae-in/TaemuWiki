// region report
suspend fun report(platform: String, shop: MenuShop) {
    try {
        println("$platform: " + shop.menus().joinToString { it.name })
    } catch (failure: MenuUnavailable) {
        val cause = failure.cause!!
        println("$platform: ${failure.message}")
        println("  원인 ${cause::class.simpleName}, Exception인가? ${cause is Exception}")
    }
}
// endregion
