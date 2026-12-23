// 07-05 안정성 단계와 opt-in — 실험 표시를 만들고, 받아들이고, 전파한다
package core.intro

// region marker
@RequiresOptIn(message = "추천 기능은 실험 중이에요. 이름과 동작이 예고 없이 바뀔 수 있어요.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class ExperimentalRecommendation

@ExperimentalRecommendation
fun recommend(history: List<String>): String? =
    history.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key   // 가장 많이 본 것
// endregion

// region opt-in
/** 받아들이기: 여기서만 쓰고, 이 함수를 부르는 쪽에는 알리지 않는다. */
@OptIn(ExperimentalRecommendation::class)
fun homeMessage(history: List<String>): String =
    recommend(history)?.let { "$it 어때요?" } ?: "아직 추천할 것이 없어요"
// endregion

// region propagate
/** 전파하기: 이 함수를 쓰는 쪽도 실험 기능임을 알고 동의해야 한다. */
@ExperimentalRecommendation
fun recommendOr(history: List<String>, default: String): String =
    recommend(history) ?: default
// endregion
