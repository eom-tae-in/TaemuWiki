package exercise.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

enum class Level { BASIC, GOLD }

/**
 * 포인트 회사와 주고받는 카드예요. 어노테이션과 기본값을 더해요. 프로퍼티의 이름은 바꾸지 않아요.
 *
 * 문제 1. 회사는 owner를 "owner_name"이라고 적어요. level이 BASIC이면 적지 않아요.
 * 문제 2. 작년에 저장한 글에는 "owner_name" 대신 "nick"이 있고, level이 없어요.
 */
data class PointCard(val owner: String, val points: Int, val level: Level)

/** 문제 1. 카드를 글로 적어요. */
fun writeCard(card: PointCard): String = TODO("문제 1")

/** 문제 2. 올해 글과 작년 글을 모두 읽어요. 모르는 이름은 무시하고, 모르는 level은 BASIC으로 읽어요. */
fun readCard(text: String): PointCard = TODO("문제 2")

/** 문제 3. "kind"가 earn, spend인 갈래예요. 어노테이션을 더해요. */
sealed interface PointEvent
data class Earned(val points: Int) : PointEvent
data class Spent(val points: Int, val at: String) : PointEvent

/** 문제 3. 기록을 글로 적어요. 갈래의 이름표는 "type"이 아니라 "kind"예요. */
fun writeHistory(events: List<PointEvent>): String = TODO("문제 3")

/** 문제 4. 기록을 읽어 남은 포인트를 셈해요. 처음 보는 갈래는 0점으로 쳐요. */
fun balanceOf(history: String): Int = TODO("문제 4")

data class Won(val amount: Int)

/** 문제 5. Won(5000)을 "5,000원"으로 적고, 읽을 때는 "5,000원"과 "5000원"을 모두 받아요. 다른 모양이면 IllegalArgumentException이에요. */
object WonAsText : KSerializer<Won> {
    override val descriptor: SerialDescriptor get() = TODO("문제 5")
    override fun serialize(encoder: Encoder, value: Won): Unit = TODO("문제 5")
    override fun deserialize(decoder: Decoder): Won = TODO("문제 5")
}

/** 문제 6. 손님이 올린 글이에요. 못 읽거나, 이름이 비었거나, 포인트가 음수면 null이에요. */
fun cardFromCustomer(text: String): PointCard? = TODO("문제 6")
