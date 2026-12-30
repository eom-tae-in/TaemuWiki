// 노트: 49-03~49-08. 테스트 도구를 하나씩 켜 보는 독립 프로젝트.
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

rootProject.name = "testing-lab"

include("junit")      // 49-03 JUnit의 기능
include("power")      // 49-04 power-assert
include("doubles")    // 49-05 페이크와 목
include("store")      // 49-06 통합 테스트
include("properties") // 49-07 속성 기반 테스트와 스냅숏
include("coverage")   // 49-08 커버리지
