// region web
@OptIn(ExperimentalWasmJsInterop::class)
fun webWon(amount: Int): String = js("amount.toLocaleString('ko-KR') + '원'")
// endregion
