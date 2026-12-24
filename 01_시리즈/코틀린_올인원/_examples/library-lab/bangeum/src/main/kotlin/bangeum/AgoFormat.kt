package bangeum

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toKotlinDuration

// region core
/** 지난 시간을 읽는 말로 바꾸는 규칙. 만든 뒤에는 바뀌지 않는다. */
public class AgoFormat private constructor(
    private val justNow: Duration,
    private val style: AgoStyle,
) {
    /** [elapsed]가 음수면 [IllegalArgumentException]을 던진다. */
    public fun format(elapsed: Duration): String {
        require(!elapsed.isNegative()) { "지난 시간이 음수예요: $elapsed" }
        if (elapsed < justNow) return "방금 전"
        return words(elapsed) + if (style == AgoStyle.FULL) " 전" else ""
    }
    // endregion

    // region to-string
    /** 로그에서 읽을 설정값. 모양은 약속하지 않는다. */
    override fun toString(): String =
        "AgoFormat(justNow=$justNow, style=$style)"
    // endregion

    // region java-format
    /** 자바에서 쓰는 문. 코틀린에서는 [kotlin.time.Duration]을 넘긴다. */
    public fun format(elapsed: java.time.Duration): String =
        format(elapsed.toKotlinDuration())
    // endregion

    private fun words(elapsed: Duration): String = when {
        elapsed.inWholeDays > 0 -> "${elapsed.inWholeDays}일"
        elapsed.inWholeHours > 0 -> "${elapsed.inWholeHours}시간"
        elapsed.inWholeMinutes > 0 -> "${elapsed.inWholeMinutes}분"
        else -> "${elapsed.inWholeSeconds}초"
    }

    // region builder
    /** [AgoFormat]의 설정. 적지 않은 것은 기본값을 쓴다. */
    public class Builder internal constructor() {
        /** 이보다 짧으면 `방금 전`이라고 적는다. 기본은 1분이다. */
        public var justNow: Duration = 1.minutes

        /** 뒤에 `전`을 붙일지. 기본은 [AgoStyle.FULL]이다. */
        public var style: AgoStyle = AgoStyle.FULL
        // endregion

        // region java-builder
        /** 자바에서 이어 부르는 [justNow]다. */
        public fun justNow(limit: java.time.Duration): Builder =
            apply { justNow = limit.toKotlinDuration() }

        /** 자바에서 이어 부르는 [style]이다. */
        public fun style(style: AgoStyle): Builder =
            apply { this.style = style }

        /** 지금까지 적은 설정으로 만든다. */
        public fun build(): AgoFormat = AgoFormat(justNow, style)
        // endregion
    }

    // region companion
    /** 미리 만들어 둔 규칙과 자바에서 쓰는 시작점. */
    public companion object {
        /** 1분부터 세고 `3분 전`으로 적는다. */
        @JvmStatic
        public val Default: AgoFormat = AgoFormat {}

        /** 자바에서 설정을 시작한다. */
        @JvmStatic
        public fun builder(): Builder = Builder()
    }
    // endregion
}

// region factory
/** 바꾸고 싶은 것만 적어 [AgoFormat]을 만든다. */
@JvmSynthetic
public fun AgoFormat(configure: AgoFormat.Builder.() -> Unit): AgoFormat =
    AgoFormat.Builder().apply(configure).build()
// endregion
