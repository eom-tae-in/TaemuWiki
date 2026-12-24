package cafe

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

// region app
@SpringBootApplication
@ConfigurationPropertiesScan
class CafeApplication

fun main(args: Array<String>) {
    runApplication<CafeApplication>(*args)
}
// endregion
