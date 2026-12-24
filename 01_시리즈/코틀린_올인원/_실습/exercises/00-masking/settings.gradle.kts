// 과제 "라이브러리 게시 리허설"의 독립 프로젝트.
// 시리즈 폴더에서: _examples/gradlew -p _실습/exercises/00-masking check --continue
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "masking-rehearsal"

include("masking", "processor", "plugin") // 채울 모듈
include("cafe")                           // 1~4단계 채점: 라이브러리를 쓰는 앱
include("rehearsal")                      // 5~6단계 채점: 기록과 게시한 파일
