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
        jvmMain.dependencies {
            implementation(libs.kotlinx.coroutines.test)   // 시각화 실행 기록을 가상 시간으로 만든다
            implementation(libs.kotlinx.coroutines.slf4j)
            implementation(libs.slf4j.jdk14)   // MDC가 실제로 값을 담는 구현
            implementation(libs.kotlinx.coroutines.reactor)
            implementation(libs.reactor.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmTest.dependencies {
            implementation(libs.kotlinx.coroutines.debug)
            implementation(libs.lincheck)
        }
    }
}

val repoRoot = rootDir.parentFile   // 시리즈 폴더

fun JavaExec.jvmMainTask(mainClassName: String) {
    group = "verification"
    val main = kotlin.jvm().compilations.getByName("main")
    classpath(main.output.allOutputs, configurations.getByName("jvmRuntimeClasspath"))
    mainClass.set(mainClassName)
    args("--root", repoRoot.absolutePath)
}

fun JavaExec.traceTask(mode: String) {
    jvmMainTask("conc.trace.TraceMainKt")
    args(mode)
}

tasks.register<JavaExec>("measureCost") {
    description = "스레드·가상 스레드·코루틴의 생성 비용을 재서 시각화 V35의 measure.json을 다시 만든다 (CI에서는 돌리지 않는다)"
    jvmMainTask("conc.trace.CostMainKt")
}

tasks.register<JavaExec>("generateTraces") {
    description = "시각화 실행 기록(.tools/viz/scenes/*/trace.json)과 기대 출력(_examples/golden/)을 다시 만든다"
    traceTask("--write")
}

tasks.register<JavaExec>("verifyTraces") {
    description = "커밋된 실행 기록·기대 출력이 실제 실행과 같은지 확인한다"
    traceTask("--check")
}
