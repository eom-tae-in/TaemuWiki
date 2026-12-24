// 노트: 62-02_느린_Gradle_구성_단계. 할 일을 적어만 두는 빌드
// region git
// 물을 때까지 부르지 않는다
val commitName = providers.exec {
    commandLine("git", "describe", "--always", "--dirty")
}.standardOutput.asText.map { it.trim() }
// endregion

subprojects {
    apply(plugin = "java-library")
    dependencies { "implementation"("org.jetbrains.kotlin:kotlin-stdlib:2.5.0") }
    version = "1.0"

    // region build-info
    tasks.register<WriteProperties>("buildInfo") {
        destinationFile = layout.buildDirectory.file("build-info.properties")
        property("commit", commitName)
    }
    // endregion

    // region fast
    // 목록이 아니라 "나중에 풀 것"을 쥔다
    val jars: FileCollection = configurations["runtimeClasspath"]
    val sources: FileTree = fileTree(rootDir) { include("**/*.kts") }

    tasks.register("stock-report") {   // 부를 때만 만든다
        inputs.files(jars, sources)
        doLast {
            val lines = sources.sumOf { it.readLines().size }
            println("$lines 줄, ${jars.map { it.name }}")
        }
    }
    // endregion
}
