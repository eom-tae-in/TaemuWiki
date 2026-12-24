package masking

/** 붙인 프로퍼티는 글자로 적을 때 가린다. */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
public annotation class Secret

// region mask
/** [text]를 `***`로 가린다. */
public fun mask(text: String): String = mask(text, keep = 0)

/** 끝의 [keep]글자만 남기고 가린다. 남길 것이 전부라면 남기지 않는다. */
public fun mask(text: String, keep: Int): String {
    require(keep >= 0) { "남길 글자 수는 0부터예요: $keep" }
    return if (keep < text.length) "***" + text.takeLast(keep) else "***"
}
// endregion
