package moduta

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

/** 역할은 프로필로 골라요: rental, relay, rewards, desk, stats, maps, notify. 역할마다 프로세스를 따로 띄워요. */
@SpringBootApplication
@EnableScheduling
class App

fun main(args: Array<String>) { runApplication<App>(*args) }
