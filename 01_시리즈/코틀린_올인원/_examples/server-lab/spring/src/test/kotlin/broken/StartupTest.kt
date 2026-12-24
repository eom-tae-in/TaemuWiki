package broken

import cafe.CafeProperties
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class StartupTest {
    private val runner = ApplicationContextRunner()

    @Configuration
    final class Closed {
        @Bean
        fun menu(): String = "라테"
    }

    @Configuration
    class Hidden {
        @Bean
        internal fun secretMenu(): String = "비밀 라테"
    }

    // region nullable-bean
    class Car
    class Garage(val car: Car?)

    @Configuration
    class GarageConfig {
        @Bean
        fun garage(car: Car?): Garage = Garage(car)   // Car가 없어도 된다
    }
    // endregion

    @EnableConfigurationProperties(CafeProperties::class)
    class Settings

    private fun failure(vararg configs: Class<*>, property: String = "a=b"): String {
        var message = ""
        runner.withUserConfiguration(*configs).withPropertyValues(property).run { context ->
            message = generateSequence(context.startupFailure) { it.cause }.joinToString("\n") { it.message.orEmpty() }
        }
        return message
    }

    @Test
    fun aFinalConfigurationIsRejected() {
        assertContains(failure(Closed::class.java), "may not be final")
    }

    @Test
    fun aMissingNameStopsTheStart() {
        val message = failure(Settings::class.java, property = "cafe.max-cups=3")
        assertContains(message, "parameter name")
    }

    @Test
    fun defaultsAreUsedForMissingSettings() {
        runner.withUserConfiguration(Settings::class.java).withPropertyValues("cafe.name=시험").run { context ->
            assertEquals(CafeProperties("시험", maxCups = 10), context.getBean(CafeProperties::class.java))
        }
    }

    @Test
    fun internalChangesTheBeanName() {
        runner.withUserConfiguration(Hidden::class.java).run { context ->
            val name = context.getBeanNamesForType(String::class.java).single()
            assertContains(name, "secretMenu$")
        }
    }

    // region nullable-bean-test
    @Test
    fun aNullableBeanMayBeMissing() {
        runner.withUserConfiguration(GarageConfig::class.java).run { context ->
            assertNull(context.getBean(Garage::class.java).car)
        }
    }
    // endregion
}
