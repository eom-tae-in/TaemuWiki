// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 07-05_안정성_단계와_opt-in §4. 앞부분의 선언은 core/intro/OptInApi.kt를 줄인 것이다.
package core.intro.errors

@RequiresOptIn(message = "추천 기능은 실험 중이에요. 이름과 동작이 예고 없이 바뀔 수 있어요.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class ExperimentalRecommendation

@ExperimentalRecommendation
fun recommend(history: List<String>): String? = history.lastOrNull()

@OptIn(ExperimentalRecommendation::class)
fun homeMessage(history: List<String>): String = recommend(history) ?: "아직 추천할 것이 없어요"

@ExperimentalRecommendation
fun recommendOr(history: List<String>, default: String): String = recommend(history) ?: default

// region missing-opt-in
val a = recommend(listOf("만화")) // ❌ 컴파일 오류(OPT_IN_USAGE_ERROR)
val b = recommendOr(listOf("만화"), default = "소설") // ❌ 컴파일 오류(OPT_IN_USAGE_ERROR)
val c = homeMessage(listOf("만화"))      // 안에서 받아들였으므로 표시가 필요 없다
// endregion
