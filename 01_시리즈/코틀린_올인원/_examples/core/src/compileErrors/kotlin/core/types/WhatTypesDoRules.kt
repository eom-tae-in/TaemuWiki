// 노트: 10-01_타입이_하는_일
package core.types.errors

// region wrong-order
class Wallet(val owner: String)

fun pay(from: Wallet, to: Wallet, amount: Int) {}

fun wrongOrder(minji: Wallet, junho: Wallet) {
    pay(4_500, minji, junho) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
}
// endregion
