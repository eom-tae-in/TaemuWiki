// 노트: 62-03, 62-10, 62-11, 62-14, 62-16. 실무에서 겪는 사고를 작게 되살리고, 고친 뒤를 견주는 독립 프로젝트.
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

rootProject.name = "case-lab"

include("cafe")         // 62-10 자바가 준 null, 62-11 초기화 순서, 62-14 박싱, 62-16 쿠폰을 쓰는 앱
include("coupon")       // 62-16 직렬화 플러그인이 빠진 모듈 (일부러)
include("coupon-fixed") // 62-16 플러그인을 켠 모듈
include("price-old", "price-new") // 62-03 같은 라이브러리의 1.0과 1.0.1
include("receipt")      // 62-03 1.0과 함께 컴파일한 다른 팀의 라이브러리
