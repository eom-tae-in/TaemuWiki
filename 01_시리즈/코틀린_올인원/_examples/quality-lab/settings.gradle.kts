// 노트: 51-01~51-05. 컨벤션 검사, 정적 분석, 포매팅, 문서, CI의 문지기를 해 보는 독립 프로젝트.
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

rootProject.name = "quality-lab"

include("style")     // 51-01, 51-03 ktlint와 ktfmt
include("lint")      // 51-02 컴파일러 경고와 detekt
include("handbook")  // 51-04, 51-05 KDoc, Dokka, ABI 검사
