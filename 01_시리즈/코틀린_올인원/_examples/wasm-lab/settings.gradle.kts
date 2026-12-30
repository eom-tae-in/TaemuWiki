// 노트: 42-01~42-05, 42-99. 코틀린을 WebAssembly로 만들어 속 모양, 두 타깃, 상호운용, 빠르기와 크기, 스택 읽기를 해 보는 독립 프로젝트.
// 실행: ../gradlew -p . check
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "wasm-lab"

include("counter") // 42-01 만들어진 WebAssembly 읽기
include("clock")   // 42-02 wasmJs와 wasmWasi에서 같은 코드
include("door")    // 42-03 자바스크립트와 주고받기, 42-99 계산대
include("race")    // 42-04 같은 계산을 JVM, JS, Wasm에서 재기
include("crash")   // 42-05 스택과 소스 맵
