// 노트: 44-01~44-05, 44-99, 45-02, 45-04~45-06. 같은 코틀린을 JVM, JS, Wasm에서 돌리며 소스셋, expect/actual, 의존성, 산출물을 보는 독립 프로젝트.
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

rootProject.name = "kmp-lab"

include("coupon")  // 44-01 같은 규칙을 세 플랫폼에서
include("till")    // 44-02 소스셋 나누기
include("printer") // 44-03 expect와 actual, 인터페이스
include("ledger")  // 44-04 공통 의존성과 플랫폼 의존성
include("stand")   // 44-99 모듈끼리 이어 쓰기
include("points")  // 45-04 멀티플랫폼 테스트
include("pickup")  // 45-02 코드 공유 전략
include("slip")    // 45-06 몸마다 규칙이 달라 1원이 어긋나는 예
include("stamps")  // 45-05 라이브러리 게시. 받아 쓰는 쪽은 visitor
