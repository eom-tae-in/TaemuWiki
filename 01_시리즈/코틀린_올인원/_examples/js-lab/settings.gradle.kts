// 노트: 41-01~41-06. 코틀린을 자바스크립트로 만들어 실행 순서, 모듈, 상호운용, 달라지는 동작, 크기를 보는 독립 프로젝트.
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

rootProject.name = "js-lab"

include("kiosk")   // 41-01 실행 순서, 41-03 자바스크립트 패키지 쓰기, 41-05 코루틴
include("menu")    // 41-02 모듈, 41-03 코틀린을 내보내기
include("numbers") // 41-04 같은 코드를 JVM과 JS에서 견주기
include("output")  // 41-06 만들어진 코드 읽기
include("orders")  // 62-15 JSON을 지나며 바뀌는 주문 번호
