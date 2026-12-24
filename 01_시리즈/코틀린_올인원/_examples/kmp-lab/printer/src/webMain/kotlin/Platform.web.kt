// region actual
@OptIn(ExperimentalWasmJsInterop::class)
actual fun won(amount: Int): String =
    js("amount.toLocaleString('ko-KR') + '원'")
// endregion
