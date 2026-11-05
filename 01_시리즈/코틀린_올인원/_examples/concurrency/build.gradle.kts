// 동시성·코루틴 예제와 시각화용 실행 기록(trace) 생성기.
// 파일럿(중단과 재개)은 표준 라이브러리의 kotlin.coroutines만 씁니다.
plugins {
    id("kai.kmp-core")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

val repoRoot = rootDir.parentFile   // 시리즈 폴더

fun JavaExec.traceTask(mode: String) {
    group = "verification"
    val main = kotlin.jvm().compilations.getByName("main")
    classpath(main.output.allOutputs, configurations.getByName("jvmRuntimeClasspath"))
    mainClass.set("conc.trace.TraceMainKt")
    args("--root", repoRoot.absolutePath, mode)
}

tasks.register<JavaExec>("generateTraces") {
    description = "시각화 실행 기록(.tools/viz/scenes/*/trace.json)과 기대 출력(_examples/golden/)을 다시 만든다"
    traceTask("--write")
}

tasks.register<JavaExec>("verifyTraces") {
    description = "커밋된 실행 기록·기대 출력이 실제 실행과 같은지 확인한다"
    traceTask("--check")
}
