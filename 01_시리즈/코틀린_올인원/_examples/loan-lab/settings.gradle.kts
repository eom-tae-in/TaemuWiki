// 노트: 53-06, 53-07. 모듈 경계와 의존성 방향, 포트와 어댑터를 해 보는 독립 프로젝트.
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

rootProject.name = "loan-lab"

include("tangled-store")  // 53-06 규칙이 저장소를 바라보는 배치
include("tangled-rules")
include("loan")           // 53-06, 53-07 규칙과 포트. 바깥을 모른다
include("loan-file")      // 포트를 파일로 구현하는 어댑터
include("app")            // 둘을 잇는 조립 자리
