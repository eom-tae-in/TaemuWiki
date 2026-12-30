// 노트: 46-01, 시각화 V31. 어떤 줄이 언제 실행되는지 찍어 보는 작은 독립 프로젝트. 플러그인도 소스도 없다.
// 실행: ../gradlew -p . :app:pack
// region settings
rootProject.name = "lifecycle-lab"
println("① 초기화: settings.gradle.kts")
include("calendar", "app")
// endregion
