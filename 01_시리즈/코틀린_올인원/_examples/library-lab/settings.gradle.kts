// 노트: 53-01~53-05, 54 파트, 55 파트. "3분 전"을 만드는 작은 라이브러리를 설계하고, 바꾸고, 내놓아 보는 독립 프로젝트.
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

rootProject.name = "library-lab"

include("first-draft") // 53-01 처음 쓴 판
include("bangeum")     // 53-01~53-05, 55 다듬은 라이브러리
include("chat")        // 53-03, 53-05 라이브러리를 쓰는 앱(코틀린과 자바)
include("compat")      // 54-01, 54-02 옛 판과 새 판을 바꿔 끼워 재기
