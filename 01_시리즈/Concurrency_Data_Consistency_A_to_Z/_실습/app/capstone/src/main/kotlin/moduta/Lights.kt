package moduta

/** 장애 때 기능마다 무엇이라고 답할지 정해요. DB도 시계도 부르지 않아서 모든 경우를 다 넣어 볼 수 있어요. */
// #region answers
sealed interface Serve {
    data object Normal : Serve                        // 정상
    data class Limited(val say: String) : Serve       // 하되, 다르다고 말해요
    data class Hold(val say: String) : Serve          // 받아 두고, 끝나면 알려요
    data class Refuse(val say: String) : Serve        // 지금은 안 해요
}

data class Now(
    val db: Boolean,          // 원본 DB에 읽고 쓸 수 있나
    val newsSeconds: Int,     // 가장 오래 못 나간 소식은 몇 초 됐나
    val cache: Boolean,       // 지도 캐시가 답하나
    val unknownLocks: Int,    // 답을 모르는 자물쇠가 몇 개인가
)
// #endregion

const val LATE = 10
const val MANY = 5

// #region rules
fun map(now: Now) =
    if (now.cache && now.newsSeconds < LATE) Serve.Normal
    else Serve.Limited("조금 전 모습이에요")

fun rent(now: Now) = when {
    !now.db -> Serve.Refuse("지금은 빌릴 수 없어요")
    now.unknownLocks >= MANY -> Serve.Refuse("자물쇠를 점검하고 있어요")
    else -> Serve.Normal
}

fun giveBack(now: Now) =
    if (now.db) Serve.Normal
    else Serve.Hold("반납 시각을 적어 뒀어요. 연결되면 보낼게요")
// #endregion

// #region rules-rest
fun unlock(answered: Boolean) =
    if (answered) Serve.Normal
    else Serve.Hold("열렸는지 확인하고 있어요. 요금은 아직 안 붙어요")

fun points(now: Now) = when {
    !now.db -> Serve.Limited("잔액을 지금 확인할 수 없어요")
    now.newsSeconds >= LATE -> Serve.Limited("방금 받은 보상은 늦게 보여요")
    else -> Serve.Normal
}

fun spend(now: Now) =
    if (now.db) Serve.Normal else Serve.Refuse("지금은 쓸 수 없어요")
// #endregion

fun main() {
    val features = linkedMapOf<String, (Now) -> Serve>("지도 보기" to ::map, "빌리기" to ::rent, "반납" to ::giveBack, "포인트 보기" to ::points, "포인트 쓰기" to ::spend)
    val days = linkedMapOf(
        "평소" to Now(true, 1, true, 0), "소식이 밀림" to Now(true, 240, true, 0), "캐시가 답 없음" to Now(true, 1, false, 0),
        "자물쇠 다섯이 모름" to Now(true, 1, true, 5), "셋이 겹침" to Now(true, 240, false, 5), "원본 DB가 답 없음" to Now(false, 240, true, 0),
    )
    for ((name, now) in days) println("$name: " + features.map { (f, rule) -> "$f ${word(rule(now))}" }.joinToString(", "))
    // #region promise
    var seen = 0
    for (db in listOf(true, false)) for (late in listOf(0, 9, 10, 600))
        for (cache in listOf(true, false)) for (locks in listOf(0, 4, 5, 50)) {
            val now = Now(db, late, cache, locks); seen++
            check(map(now) !is Serve.Refuse)               // 지도는 끄지 않아요
            check(giveBack(now) !is Serve.Refuse)          // 반납은 늘 받아요
            if (!db) check(listOf(rent(now), spend(now))   // 원본 없이는 안 줘요
                .all { it is Serve.Refuse })
        }
    // #endregion
    println("상태 ${seen}가지를 모두 넣어도 세 약속이 지켜져요")
}

fun word(s: Serve) = when (s) {
    Serve.Normal -> "정상"; is Serve.Limited -> "제한"; is Serve.Hold -> "보류"; is Serve.Refuse -> "거절"
}
