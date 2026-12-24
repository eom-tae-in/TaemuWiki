package exercise.cafe

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.delay
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

fun openDatabase(url: String): Database {
    val pool = HikariDataSource(HikariConfig().apply { jdbcUrl = url; maximumPoolSize = 10 })
    return Database.connect(pool).also { transaction(it) { SchemaUtils.create(OrderTable) } }
}

/** 가끔 늦고 가끔 끊기는 점수 서버 흉내 */
private val shakyPoints = Points { member ->
    delay(Random.nextLong(50, 400))
    if (Random.nextInt(5) == 0) throw IOException("점수 서버가 끊겼어요")
    member * 10
}

fun main() {
    val orders = DbOrders(openDatabase("jdbc:h2:mem:cafe;DB_CLOSE_DELAY=-1"))
    val meters = PrometheusMeterRegistry(PrometheusConfig.DEFAULT)
    embeddedServer(Netty, port = 8080, host = "127.0.0.1") {
        cafe(orders, shakyPoints, meters)
    }.start(wait = true)
}
