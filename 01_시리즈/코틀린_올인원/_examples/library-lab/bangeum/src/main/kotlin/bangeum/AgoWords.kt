package bangeum

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

// region words
/** 지난 시간을 다른 말로 적는 규칙. */
@SubclassOptInRequired(ExperimentalForInheritanceAgoApi::class)
public interface AgoWords {
    /** 1분이 안 됐을 때. */
    public fun justNow(): String

    /** [minutes]는 1 이상이다. */
    public fun minutesAgo(minutes: Long): String
}

/** 안정이다. 넘기기만 하는 데는 동의가 필요 없다. */
public fun Duration.toAgoText(words: AgoWords): String =
    if (this < 1.minutes) words.justNow()
    else words.minutesAgo(inWholeMinutes)
// endregion

// region english
/** 영어로 `3m ago`처럼 적는다. */
@OptIn(ExperimentalForInheritanceAgoApi::class)
public object EnglishWords : AgoWords {
    /** `just now` */
    override fun justNow(): String = "just now"

    /** `3m ago` */
    override fun minutesAgo(minutes: Long): String = "${minutes}m ago"
}
// endregion
