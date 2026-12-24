// 노트: 57-01~57-03. 느린 까닭을 가르고, 멈춘 프로그램을 들여다보고, 버전을 나눠 올려 보는 독립 프로젝트.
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

rootProject.name = "ops-lab"

include("slow")    // 57-01 백분위수, 계산과 기다림, 줄 서기
include("clinic")  // 57-02 메트릭과 덤프
include("upgrade") // 57-03 컴파일러는 새것, 언어 규칙은 옛것
