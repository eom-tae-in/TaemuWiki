package cafe

import kotlin.test.Test
import kotlin.test.assertEquals
import org.springframework.beans.factory.getBean
import org.springframework.beans.factory.getBeansOfType
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders

class MenuTest {
    // region mvc
    private val board = MenuBoard(Menu("라테", 4500), Menu("모카", 5000))
    private val mvc = MockMvcBuilders.routerFunctions(menuRoutes(board)).build()

    @Test
    fun aMenuHasAPrice() {
        mvc.get("/menu/{name}", "모카") {
            accept = APPLICATION_JSON
        }.andExpect {
            status { isOk() }
            jsonPath("$.price") { value(5000) }
        }
    }
    // endregion

    @Test
    fun theBoardAndTheMissingMenu() {
        mvc.get("/menu").andExpect { jsonPath("$.length()") { value(2) } }
        mvc.get("/menu/없음").andExpect { status { isNotFound() } }
    }

    // region profile
    private val runner = ApplicationContextRunner()
        .withUserConfiguration(MenuConfig::class.java)

    @Test
    fun theWinterMenuAppearsInWinter() {
        runner.run { context ->
            assertEquals(0, context.getBeansOfType<Menu>().size)
        }
        runner.withPropertyValues("spring.profiles.active=winter").run {
            assertEquals(Menu("뱅쇼", 6000), it.getBean<Menu>())
        }
    }
    // endregion
}
