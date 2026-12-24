// region slow
subprojects {
    apply(plugin = "java-library")
    dependencies { "implementation"("org.jetbrains.kotlin:kotlin-stdlib:2.5.0") }

    version = "1.0-" + commitName()   // ① 모듈마다 git을 부른다

    val jars = configurations["runtimeClasspath"].files.map { it.name }   // ② 의존성을 지금 푼다

    tasks.create("stock-report") {   // ③ 태스크를 지금 만들고
        val lines = rootDir.walk().filter { it.extension == "kts" }.sumOf { it.readLines().size }   // 파일도 지금 읽는다
        doLast { println("$lines 줄, $jars") }
    }
}

fun commitName(): String =
    ProcessBuilder("git", "describe", "--always", "--dirty").start().inputStream.bufferedReader().readText().trim()
// endregion
