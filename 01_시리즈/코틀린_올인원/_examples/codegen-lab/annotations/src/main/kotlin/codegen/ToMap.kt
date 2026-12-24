package codegen

// region annotation
/** 붙이면 `toMap()`을 만들어 준다. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class ToMap
// endregion
