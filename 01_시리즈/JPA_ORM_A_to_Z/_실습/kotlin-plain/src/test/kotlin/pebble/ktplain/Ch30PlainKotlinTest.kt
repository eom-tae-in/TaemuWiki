package pebble.ktplain

import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.ManyToOne
import java.lang.reflect.Modifier
import pebble.lab.Observation
import pebble.lab.SqlTrace
import pebble.lab.Variant
import org.hibernate.Hibernate
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@Entity(name = "PlainRider") class PlainRider(@Id var id: Long, var name: String)

// #region defaults
@Entity(name = "DefaultRider") class DefaultRider(@Id var id: Long = 0, var name: String = "")      // 기본값을 다 주면 생성자는 생겨요
@Entity(name = "DefaultRide") class DefaultRide(@Id var id: Long = 0, @ManyToOne(fetch = FetchType.LAZY) var rider: DefaultRider? = null)
// #endregion

/** 30장. JPA 플러그인 없이 컴파일한 Kotlin 엔티티. */
class Ch30PlainKotlinTest {

    @Test @DisplayName("플러그인이 없으면 기본 생성자가 없고, 있어도 클래스가 final이다")
    fun withoutPlugin() {
        val log = Observation.start("30-kotlin-plain")
        log.line("PlainRider: 인자 없는 생성자 %s, final %s", PlainRider::class.java.declaredConstructors.any { it.parameterCount == 0 }, Modifier.isFinal(PlainRider::class.java.modifiers))
        try {
            Variant.of(PlainRider::class.java).use { v ->
                v.run { em -> em.persist(PlainRider(1, "가은")) }
                v.run { em -> em.find(PlainRider::class.java, 1L) }
            }
            log.line("find 성공")
        } catch (e: RuntimeException) { log.line("find: %s", generateSequence<Throwable>(e) { it.cause }.last().let { "${it.javaClass.simpleName}: ${it.message}" }) }

        Variant.of(DefaultRider::class.java, DefaultRide::class.java).use { v ->
            v.run { em -> val rider = DefaultRider(1, "가은"); em.persist(rider); em.persist(DefaultRide(1, rider)) }
            SqlTrace.clear()
            val loaded = v.call { em -> Hibernate.isInitialized(em.find(DefaultRide::class.java, 1L).rider) }
            log.line("DefaultRide: find 뒤 LAZY 연관을 읽었나 %s, SELECT %d번", loaded, SqlTrace.count("select"))
        }
        log.save()
    }
}
