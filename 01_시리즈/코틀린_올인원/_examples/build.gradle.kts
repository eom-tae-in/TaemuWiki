// 루트 집계 태스크: ./gradlew -p examples verifyAll
tasks.register("verifyAll") {
    group = "verification"
    description = "예제 테스트(모든 타깃)와 컴파일 실패 기대·바이트코드 스냅숏·실행 기록 검사를 한 번에 실행한다"
    dependsOn(
        ":core:allTests",
        ":concurrency:allTests",
        ":java-interop:test",
        ":metaprogramming:test",
        ":previews:test",
        ":compiler-lab:test",
        ":web-basics:test",
        ":serialization:allTests",
        ":datetime:allTests",
        ":libraries:allTests",
        ":official-tour:test",
        ":benchmarks:compileKotlin",
        ":platform-benchmarks:compileKotlinJvm",
        ":platform-benchmarks:compileKotlinJs",
        ":platform-benchmarks:compileKotlinWasmJs",
        ":verifier:verifyCompileErrors",
        ":verifier:verifyBytecodeSnapshots",
        ":concurrency:verifyTraces",
        ":command-line:test",
        gradle.includedBuild("first-project").task(":test"),
        gradle.includedBuild("gradle-lab").task(":calendar:test"),
        gradle.includedBuild("gradle-lab").task(":planner:test"),
        gradle.includedBuild("gradle-lab").task(":app:jar"),
        gradle.includedBuild("lifecycle-lab").task(":app:pack"),
        gradle.includedBuild("convention-lab").task(":calendar:test"),
        gradle.includedBuild("convention-lab").task(":planner:test"),
        gradle.includedBuild("convention-lab").task(":app:jar"),
        gradle.includedBuild("recompile-lab").task(":kiosk:classes"),
        gradle.includedBuild("codegen-lab").task(":app:test"),
        gradle.includedBuild("codegen-lab").task(":old-app:test"),
        gradle.includedBuild("codegen-lab").task(":plugin-app:test"),
        gradle.includedBuild("codegen-lab").task(":official:test"),
    )
}
