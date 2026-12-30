// 노트: 13-02_객체_초기화_순서. 시각화 V08이 이 파일의 영역을 쓴다.
package core.classes

// region one-class
class Recipe(name: String, log: MutableList<String>) {
    val title = "[$name]".also { log += "title" }

    init {
        log += "init 1: $title"
    }

    val steps = 3.also { log += "steps" }

    init {
        log += "init 2: $steps"
    }

    constructor(log: MutableList<String>) : this("이름 없음", log) {
        log += "부 생성자 본문"
    }
}
// endregion

// region base-calls-open
open class Screen(log: MutableList<String>) {
    init {
        log += "Screen: ${title()}"
    }

    open fun title(): String = "화면"
}

class ProfileScreen(name: String, log: MutableList<String>) : Screen(log) {
    private val heading: String = "$name 님"

    init {
        log += "ProfileScreen: ${title()}"
    }

    override fun title(): String = heading
}
// endregion

// region open-property
open class Shape {
    open val sides: Int = 0
    val summary: String = "변이 ${sides}개"       // 만들어지는 중에 읽는다
}

class Triangle : Shape() {
    override val sides: Int = 3
}

class Square : Shape() {
    override val sides: Int get() = 4            // 저장하지 않고 그때 계산한다
}
// endregion

// region fixed
abstract class SafeScreen(private val title: String) {
    fun show(): String = "화면: $title"
}

class SafeProfile(name: String) : SafeScreen(title = "$name 님")
// endregion

// region leaking
class Registry {
    val names = mutableListOf<String>()
    fun register(item: Member) {
        names += item.describe()
    }
}

class Member(registry: Registry, val name: String) {
    init {
        registry.register(this)                   // 다 만들어지기 전에 밖으로 나간다
    }

    private val grade: Int = 5

    fun describe(): String = "$name ${grade}등급"
}
// endregion
