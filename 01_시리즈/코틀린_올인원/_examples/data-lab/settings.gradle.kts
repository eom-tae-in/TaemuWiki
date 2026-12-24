// 노트: 61-01~61-04. 노트북 엔진, 표와 그래프, 스크립트, 명령줄 도구를 하나씩 해 보는 독립 프로젝트.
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

rootProject.name = "data-lab"

include("notebook")   // 61-01 칸을 하나씩 돌리는 작은 엔진
include("table")      // 61-02 DataFrame과 Kandy
include("automation") // 61-03 .main.kts와 우리만의 스크립트
include("tool")       // 61-04 명령줄 도구
