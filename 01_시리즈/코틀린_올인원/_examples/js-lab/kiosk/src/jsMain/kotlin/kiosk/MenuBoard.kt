package kiosk

// region lazy
val board: List<String> = run {
    prepared += "메뉴판을 만들었다"
    listOf("라떼", "케이크")
}

fun greeting(): String = "어서 오세요"
// endregion
