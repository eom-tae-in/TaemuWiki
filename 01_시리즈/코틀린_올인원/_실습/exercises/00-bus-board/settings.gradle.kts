// 과제 "어디서나 버스 안내판"의 독립 프로젝트.
// 시리즈 폴더에서: _examples/gradlew -p _실습/exercises/00-bus-board check --continue
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "bus-board"

include("shared") // 채울 모듈
include("grader") // 채점: 켜 둔 타깃마다 같은 테스트를 돌린다
include("demo")   // 서버를 켰다 끄며 안내판을 보는 프로그램
