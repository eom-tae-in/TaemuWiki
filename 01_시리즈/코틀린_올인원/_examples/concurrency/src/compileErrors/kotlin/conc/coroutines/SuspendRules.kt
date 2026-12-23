// 컴파일되지 않아야 하는 예제. 노트: 25-01_중단_함수(suspend)
package conc.coroutines.errors

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region call
suspend fun temperature(city: String): Int {
    delay(100)
    return city.length * 10
}

fun printTemperature(city: String) {
    println(temperature(city)) // ❌ 컴파일 오류(ILLEGAL_SUSPEND_FUNCTION_CALL)
}
// endregion

// region lambda
suspend fun sortByTemperature(cities: List<String>): List<String> {
    val byTemperature = Comparator<String> { a, b ->
        temperature(a) - temperature(b) // ❌ 컴파일 오류(NON_LOCAL_SUSPENSION_POINT)
    }
    return cities.sortedWith(byTemperature)
}
// endregion

// region property
class City(val name: String) {
    suspend val degrees: Int // ❌ 컴파일 오류(WRONG_MODIFIER_TARGET)
        get() = 0
}
// endregion

// region no-scope
suspend fun startTogether() {
    launch { delay(100) } // ❌ 컴파일 오류(DEPRECATION_ERROR)
}
// endregion
