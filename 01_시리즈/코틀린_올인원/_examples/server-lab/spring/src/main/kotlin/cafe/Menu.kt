package cafe

import org.springframework.beans.factory.BeanRegistrarDsl
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.web.servlet.function.ServerRequest
import org.springframework.web.servlet.function.ServerResponse
import org.springframework.web.servlet.function.body
import org.springframework.web.servlet.function.router

// region board
data class Menu(val name: String, val price: Int)

class MenuBoard(private vararg val menus: Menu) {
    fun all(): List<Menu> = menus.toList()
    fun find(name: String): Menu? = menus.find { it.name == name }
}
// endregion

// region routes
fun menuRoutes(board: MenuBoard) = router {
    "/menu".nest {
        GET("") { ok().body(board.all()) }
        GET("/{name}") { request ->
            val menu = board.find(request.pathVariable("name"))
            if (menu == null) notFound().build() else ok().body(menu)
        }
    }
}
// endregion

// region beans
class MenuBeans : BeanRegistrarDsl({
    registerBean { MenuBoard(Menu("라테", 4500), Menu("모카", 5000)) }
    registerBean { menuRoutes(bean()) }

    profile("winter") {
        registerBean("winterMenu") { Menu("뱅쇼", 6000) }
    }
})

@Configuration
@Import(MenuBeans::class)
class MenuConfig
// endregion
