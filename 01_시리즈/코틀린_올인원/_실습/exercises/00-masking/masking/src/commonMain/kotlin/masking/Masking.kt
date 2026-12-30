package masking

/** 붙인 프로퍼티는 글자로 적을 때 가린다. */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.BINARY)
annotation class Secret

/** [text]를 `***`로 가린다. */
fun mask(text: String): String = TODO("1단계: 길이도 안 보이게 가려요: $text")

// TODO 4: 끝의 keep글자만 남기는 mask(text, keep)을 더해요. 위의 mask(text)는 그대로 남아야 해요.
