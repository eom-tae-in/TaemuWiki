// 노트: 58 파트. 카페 주문 서버를 JDK만으로, Ktor로, 스프링으로 만들어 보는 독립 프로젝트.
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

rootProject.name = "server-lab"

include("model")   // 58-01, 58-02 요청을 맡는 방법과 가상 스레드
include("ktor")    // 58-03~58-09 서버와 클라이언트, 테스트, 요청 파이프라인
include("exposed") // 58-16 Exposed
include("database") // 58-17 JDBC, 연결 풀, R2DBC
include("spring")  // 58-10~58-15 스프링 부트, JPA, 코루틴, DSL, 테스트
include("others")  // 58-18 Micronaut, http4k
include("observe") // 58-19 로그, 메트릭, 추적
include("startup") // 58-20 켜는 시간과 AOT 캐시
