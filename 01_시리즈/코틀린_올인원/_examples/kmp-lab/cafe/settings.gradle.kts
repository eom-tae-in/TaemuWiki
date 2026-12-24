// 노트: 45-01. 앱의 시작점과 공유 코드를 모듈로 나눈 멀티플랫폼 프로젝트.
// 실행: ../../gradlew -p . check
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "cafe"

// region modules
include("core")        // 서버와 앱이 함께 쓰는 규칙
include("shared")      // 앱끼리 함께 쓰는 코드
include("server")      // 서버의 시작점
include("desktopApp")  // 데스크톱 앱의 시작점
include("webApp")      // 웹 앱의 시작점
// endregion
