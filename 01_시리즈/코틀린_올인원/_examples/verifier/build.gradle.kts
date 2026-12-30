// 검사 도구: 컴파일 실패 기대(verifyCompileErrors)와 바이트코드 스냅숏(verify/updateBytecodeSnapshots).
// 같은 도구를 .tools/scripts/offline/verify-jvm.sh도 사용한다 (ADR-0004).
plugins {
    id("kai.jvm")
    application
}

dependencies {
    implementation(project(":core"))
    implementation(project(":concurrency"))
    implementation(project(":java-interop"))
    implementation(project(":serialization"))
    implementation(project(":libraries"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.datetime)
    implementation(libs.jspecify)
    implementation(libs.kotlin.compiler.embeddable)
    implementation(libs.kotlin.serialization.compiler.plugin)
    implementation(libs.kotlin.atomicfu.compiler.plugin)
    implementation(libs.kotlin.dataframe.compiler.plugin)
    implementation(libs.atomicfu)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.kotlinx.html)
    implementation(libs.kotlinx.dataframe.core)
}

val kotlinVersion = libs.versions.kotlin.get()
val examplesDir = rootDir
val legacyClasses = project(":platform-jvm").extensions
    .getByType<SourceSetContainer>()["main"].output.classesDirs

fun libraryJar(prefix: String): String =
    sourceSets["main"].runtimeClasspath.files.first { it.name.startsWith(prefix) && it.name.endsWith(".jar") }.absolutePath

val compileErrorModules = listOf("core", "concurrency", "java-interop", "previews", "serialization", "datetime", "libraries", "official-tour")

fun compileErrorArguments(): List<String> =
    compileErrorModules.flatMap { listOf("--dir", examplesDir.resolve("$it/src/compileErrors/kotlin").absolutePath) } + listOf(
        "--stdlib", libraryJar("kotlin-stdlib-$kotlinVersion"),
        "--library", libraryJar("kotlinx-coroutines-core-jvm-"),
        "--library", libraryJar("core-jvm"),
        "--library", libraryJar("java-interop"),
        "--library", libraryJar("jspecify-"),
        "--library", libraryJar("kotlinx-serialization-core-jvm-"),
        "--library", libraryJar("kotlinx-serialization-json-jvm-"),
        "--library", libraryJar("kotlinx-datetime-jvm-"),
        "--library", libraryJar("atomicfu-jvm-"),
        "--library", libraryJar("kotlinx-collections-immutable-jvm-"),
        "--library", libraryJar("kotlinx-html-jvm-"),
        "--library", libraryJar("dataframe-core-"),
        "--plugin", libraryJar("kotlin-serialization-compiler-plugin-embeddable-"),
        "--plugin", libraryJar("kotlin-atomicfu-compiler-plugin-embeddable-"),
        "--plugin", libraryJar("kotlin-dataframe-compiler-plugin-embeddable-"),
    )

tasks.register<JavaExec>("verifyCompileErrors") {
    group = "verification"
    description = "src/compileErrors의 각 파일이 표시한 줄에서, 표시한 진단으로만 실패하는지 확인한다"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("kai.verifier.CompileErrorsKt")
    argumentProviders.add(CommandLineArgumentProvider { compileErrorArguments() })
}

tasks.register<JavaExec>("writeCompileErrorReport") {
    group = "verification"
    description = "컴파일 실패 기대를 검사하고, 컴파일러 메시지를 _examples/golden/compile-errors.json에 기록한다 (본문 인용용)"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("kai.verifier.CompileErrorsKt")
    argumentProviders.add(CommandLineArgumentProvider {
        compileErrorArguments() + listOf(
            "--report", examplesDir.resolve("golden/compile-errors.json").absolutePath,
            "--root", examplesDir.parentFile.absolutePath,
        )
    })
}

fun JavaExec.snapshotTask(mode: String) {
    group = "verification"
    dependsOn(":platform-jvm:classes")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("kai.verifier.BytecodeSnapshotsKt")
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "--spec", examplesDir.resolve("platform-jvm/bytecode-snapshots/snapshots.txt").absolutePath,
            "--out", examplesDir.resolve("platform-jvm/bytecode-snapshots/$kotlinVersion").absolutePath,
            "--kotlin", kotlinVersion,
            "--set", "default=" + sourceSets["main"].runtimeClasspath.asPath,
            "--set", "legacy=" + legacyClasses.asPath,
            mode,
        )
    })
}

tasks.register<JavaExec>("updateBytecodeSnapshots") {
    description = "기준선 버전으로 바이트코드 스냅숏을 다시 만든다"
    snapshotTask("--write")
}

tasks.register<JavaExec>("verifyBytecodeSnapshots") {
    description = "커밋된 바이트코드 스냅숏이 현재 컴파일러 출력과 같은지 확인한다"
    snapshotTask("--check")
}
