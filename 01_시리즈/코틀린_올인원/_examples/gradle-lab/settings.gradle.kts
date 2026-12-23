// 노트: 46-02, 46-03, 46-04. 모듈 셋으로 된 작은 독립 프로젝트. 폴더째 복사해 쓸 수 있다.
// 실행: ../gradlew -p . :app:run
// region settings
rootProject.name = "gradle-lab"

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

include("calendar", "planner", "app")
// endregion
