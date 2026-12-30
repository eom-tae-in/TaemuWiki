// 노트: 14-01_프로퍼티와_접근자
package core.delegation

// region smallest
class Rectangle(val width: Int, val height: Int) {
    val area: Int get() = width * height                    // 저장하지 않고 물을 때마다 계산
}
// endregion

// region backing-field
class Thermostat {
    var celsius: Int = 20
        set(value) {
            field = value.coerceIn(10, 30)                  // field = 실제로 저장된 자리
        }

    var fahrenheit: Int                                     // 저장하지 않는다. celsius에서 계산한다
        get() = celsius * 9 / 5 + 32
        set(value) {
            celsius = (value - 32) * 5 / 9
        }
}

fun thermostat(): List<Int> {
    val room = Thermostat()
    room.celsius = 99
    val limited = room.celsius
    room.fahrenheit = 59
    return listOf(limited, room.celsius, room.fahrenheit)
}
// endregion

// region stored-or-computed
class Trip(var kilometers: Int) {
    val storedLabel: String = "${kilometers}km"             // 만들 때 한 번
    val computedLabel: String get() = "${kilometers}km"     // 물을 때마다
}

fun storedOrComputed(): List<String> {
    val trip = Trip(3)
    trip.kilometers = 10
    return listOf(trip.storedLabel, trip.computedLabel)
}
// endregion

// region initializer-skips-setter
class Level {
    var value: Int = -5                                     // 초기값은 세터를 지나지 않는다
        set(value) {
            field = maxOf(0, value)
        }
}

fun initializerSkipsSetter(): List<Int> {
    val level = Level()
    val first = level.value
    level.value = -5
    return listOf(first, level.value)
}
// endregion

// region property-or-function
class Playlist(private val seconds: List<Int>) {
    val size: Int get() = seconds.size                      // 싸고, 물어도 아무 일이 없다
    fun shuffled(): Playlist = Playlist(seconds.shuffled()) // 부를 때마다 다른 결과
}
// endregion
