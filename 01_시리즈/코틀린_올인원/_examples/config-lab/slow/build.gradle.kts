// 노트: 62-02_느린_Gradle_구성_단계. 구성하는 동안 일을 해 버리는 빌드
subprojects {
    apply(plugin = "java-library")
    dependencies { "implementation"("org.jetbrains.kotlin:kotlin-stdlib:2.5.0") }

    // region slow
    version = "1.0-" + commitName()   // ① 모듈마다 git을 부른다

    // ② 의존성을 지금 푼다
    val jars = configurations["runtimeClasspath"].files.map { it.name }

    tasks.create("stock-report") {   // ③ 태스크를 지금 만들고 파일도 지금 읽는다
        val lines = rootDir.walk()
            .filter { it.extension == "kts" }
            .sumOf { it.readLines().size }
        doLast { println("$lines 줄, $jars") }
    }
    // endregion
}

// region git
fun commitName(): String =
    ProcessBuilder("git", "describe", "--always", "--dirty").start()
        .inputStream.bufferedReader().readText().trim()
// endregion
