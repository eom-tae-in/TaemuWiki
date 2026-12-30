package bus

import java.nio.file.Path

/** 정류장마다 파일 하나. 이름에 무엇이 들어 있어도 folder 밖에는 쓰지 않는다 */
class FileShelf(private val folder: Path) : Shelf {
    override fun read(stop: String): String? = TODO("5단계")
    override fun write(stop: String, text: String): Unit = TODO("5단계")
}

fun openBoard(stop: String, server: String, folder: Path): BusBoard = TODO("5단계")
