package pebble.kt

import jakarta.persistence.Entity
import jakarta.persistence.EntityManager
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.ManyToOne
import java.lang.reflect.Modifier
import pebble.lab.Observation
import pebble.lab.SqlTrace
import pebble.lab.Variant
import org.assertj.core.api.Assertions.assertThat
import org.hibernate.Hibernate
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

// #region data-entity
@Entity(name = "KtRider")
class KtRider(@Id var id: Long, var name: String)                 // 평범한 클래스

@Entity(name = "KtRide")
data class KtRide(                                                // data class로 만든 엔티티
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var memo: String,
    @ManyToOne(fetch = FetchType.LAZY) var rider: KtRider,
)
// #endregion

// #region better-entity
// 권하는 모양: 일반 클래스 + 번호로 비교
@Entity(name = "BetterRide")
class BetterRide(memo: String, rider: KtRider) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set
    var memo: String = memo
        protected set   // 바꾸는 길을 메서드로 좁혀요
    @ManyToOne(fetch = FetchType.LAZY)
    var rider: KtRider = rider
        protected set

    fun rewrite(text: String) { memo = text.trim() }

    override fun equals(other: Any?): Boolean = this === other
            || (other is BetterRide && Hibernate.getClass(this) == Hibernate.getClass(other)
                && id != null && id == other.id)
    override fun hashCode(): Int = BetterRide::class.java.hashCode()
    override fun toString(): String = "BetterRide(id=$id)"   // 연관은 넣지 않아요
}
// #endregion

/** 30장. Kotlin 엔티티에서 플러그인과 data class가 하는 일. */
class Ch30KotlinTest {

    private fun <T> Variant.inTx(work: (EntityManager) -> T): T = call { work(it) }

    private fun lab(work: (Variant) -> Unit) = Variant.of(KtRider::class.java, KtRide::class.java, BetterRide::class.java).use { v ->
        v.run { em ->
            val rider = KtRider(1, "가은")
            em.persist(rider)
            em.persist(KtRide(memo = "출근", rider = rider))
            em.persist(BetterRide("출근", rider))
        }
        SqlTrace.clear()
        work(v)
    }

    @Test @DisplayName("플러그인이 기본 생성자를 만들고 클래스를 열어 준다")
    fun plugins() {
        val log = Observation.start("30-kotlin-plugin")
        for (type in listOf(KtRider::class.java, KtRide::class.java)) {
            log.line("%s: 인자 없는 생성자 %s, final %s", type.simpleName, type.declaredConstructors.any { it.parameterCount == 0 }, Modifier.isFinal(type.modifiers))
        }
        lab { v ->
            val loaded = v.inTx { em -> Hibernate.isInitialized(em.find(KtRide::class.java, 1L).rider) }
            log.line("find 뒤 LAZY 연관을 읽었나 %s, SELECT %d번", loaded, SqlTrace.count("select")).save()
            assertThat(loaded).isFalse()
        }
    }

    @Test @DisplayName("data class의 toString과 equals는 연관까지 건드린다")
    fun dataClass() {
        val log = Observation.start("30-kotlin-data")
        lab { v ->
            v.run { em ->
                // #region to-string
                val ride = em.find(KtRide::class.java, 1L)
                val before = SqlTrace.count("select")
                val text = "$ride"                                                  // 로그 한 줄이라고 생각하세요
                val after = SqlTrace.count("select")
                // #endregion
                log.line("toString: SELECT %d번에서 %d번으로", before, after)
                assertThat(text).startsWith("KtRide(id=1, memo=출근, rider=")
            }
            // #region hash
            val rider = v.inTx { em -> em.find(KtRider::class.java, 1L) }
            val fresh = KtRide(memo = "퇴근", rider = rider)
            val basket = hashSetOf(fresh)                                           // 저장하기 전에 집합에 담았어요
            v.run { em -> em.persist(fresh) }                                       // 이제 번호가 생겼어요
            val stillThere = fresh in basket
            // #endregion
            log.line("저장한 뒤 집합에 있나: data class %s", stillThere)
            val better = BetterRide("퇴근", rider)
            val betterBasket = hashSetOf(better)
            v.run { em -> em.persist(better) }
            log.line("                      일반 클래스 %s", better in betterBasket)

            // #region copy
            v.run { em ->
                val ride = em.find(KtRide::class.java, 1L)
                val changed = ride.copy(memo = "휴가")                                // 새 객체예요. 관리되지 않아요
                assertThat(em.contains(changed)).isFalse()
            }
            // #endregion
            log.line("copy로 바꾼 뒤 DB의 메모: %s", v.check(String::class.java, "select memo from KtRide where id = 1"))
            assertThat(stillThere).isFalse()
        }
        log.save()
    }

    @Test @DisplayName("Kotlin의 null 안전은 DB에서 온 값을 검사하지 않는다")
    fun nullFromDatabase() {
        val log = Observation.start("30-kotlin-null")
        lab { v ->
            v.jdbc.execute(if (pebble.lab.LabDb.isMySql()) "alter table KtRider modify name varchar(255) null" else "alter table KtRider alter column name drop not null")
            v.jdbc.update("update KtRider set name = null where id = 1")            // 열이 비었어요. 필드의 타입은 String이에요
            val rider = v.inTx { em -> em.find(KtRider::class.java, 1L) }
            log.line("find는 성공했어요")
            val result = runCatching { rider.name.length }
            log.line("name.length: %s", result.exceptionOrNull()?.javaClass?.simpleName ?: "값 ${result.getOrNull()}").save()
            assertThat(result.isFailure).isTrue()
        }
    }
}
