package bangeum

// region experimental
/** 새로 내놓은 기능이다. 이름과 결과가 바뀔 수 있다. */
@RequiresOptIn(
    message = "새 기능이에요. 다음 판에서 이름과 결과가 바뀔 수 있어요.",
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
public annotation class ExperimentalAgoApi
// endregion

// region inheritance
/** 쓰는 것은 안정이다. 구현하면 다음 판에서 채울 함수가 늘 수 있다. */
@RequiresOptIn(
    message = "구현하면 다음 판에서 채울 함수가 늘 수 있어요.",
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS)
public annotation class ExperimentalForInheritanceAgoApi
// endregion
