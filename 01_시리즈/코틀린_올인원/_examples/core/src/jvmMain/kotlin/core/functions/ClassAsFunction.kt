// 노트: 12-04_함수_타입. JS에서는 함수 타입을 구현하는 클래스를 만들 수 없어 JVM 소스셋에 둔다.
package core.functions

// region class-as-function
class Discount(private val percent: Int) : (Int) -> Int {
    override fun invoke(price: Int): Int = price * (100 - percent) / 100
}
// endregion
