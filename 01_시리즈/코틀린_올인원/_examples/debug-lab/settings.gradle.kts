// 노트: 50-01~50-04. 디버거, 스택 트레이스, 로깅, 빌드 진단을 해 보는 독립 프로젝트.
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

rootProject.name = "debug-lab"

include("traces")   // 50-01, 50-02 멈춰 볼 코드와 스택 트레이스
include("logging")  // 50-03 kotlin-logging, Logback, MDC
include("ledger")   // 50-04 새 코루틴에 기대는 라이브러리
include("till")     // 50-04 버전을 일부러 끌어내려 보는 앱
