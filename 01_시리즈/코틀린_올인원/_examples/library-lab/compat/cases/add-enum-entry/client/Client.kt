fun run(): String = when (defaultStyle()) {
    AgoStyle.FULL -> "3분 전"
    AgoStyle.SHORT -> "3분"
}
