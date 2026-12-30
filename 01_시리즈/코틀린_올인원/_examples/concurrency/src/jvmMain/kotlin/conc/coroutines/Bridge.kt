// 보통의 코드에서 중단 함수를 부르는 다리 (노트 25-02_코루틴_빌더)
package conc.coroutines

import kotlinx.coroutines.runBlocking

// region bridge
interface Greeter {
    fun greet(city: String): String
}

class WeatherGreeter : Greeter {
    override fun greet(city: String): String = runBlocking {
        "$city, 오늘은 ${temperature(city)}도"
    }
}
// endregion
