// region fast
val commitName = providers.exec { commandLine("git", "describe", "--always", "--dirty") }
    .standardOutput.asText.map { it.trim() }   // 물을 때까지 부르지 않는다

subprojects {
    apply(plugin = "java-library")
    dependencies { "implementation"("org.jetbrains.kotlin:kotlin-stdlib:2.5.0") }

    version = "1.0"

    val jars: FileCollection = configurations["runtimeClasspath"]   // 목록이 아니라 "나중에 풀 것"을 쥔다
    val sources: FileTree = fileTree(rootDir) { include("**/*.kts") }

    tasks.register("stock-report") {   // 부를 때만 만든다
        inputs.files(jars, sources)
        doLast {
            println("${sources.sumOf { it.readLines().size }} 줄, ${jars.map { it.name }}")
        }
    }
    tasks.register<WriteProperties>("buildInfo") {
        destinationFile = layout.buildDirectory.file("build-info.properties")
        property("commit", commitName)
    }
}
// endregion
