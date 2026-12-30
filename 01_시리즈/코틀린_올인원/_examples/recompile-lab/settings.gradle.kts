// 노트: 47-04. 한 줄을 고치면 어떤 파일이 다시 컴파일되는지 보는 독립 프로젝트.
// 실행: ../gradlew -p . :kiosk:run  (보고서는 build/reports/kotlin-build/)
rootProject.name = "recompile-lab"

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

include("menu", "kiosk")
