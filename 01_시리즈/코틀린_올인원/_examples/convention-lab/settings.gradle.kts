// 노트: 46-05. gradle-lab과 같은 모듈 셋인데, 되풀이하던 설정을 컨벤션 플러그인으로 옮겼다.
// 실행: ../gradlew -p . :app:run
// region settings
pluginManagement {
    includeBuild("build-logic")       // 우리가 만든 플러그인이 들어 있는 빌드
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "convention-lab"
include("calendar", "planner", "app")
// endregion
