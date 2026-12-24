// 노트: 45-04. 일부러 틀리게 적은 테스트 셋. 타깃마다 결과가 어떻게 갈리는지 기록하려고 둔다.
// 실행: ./record.sh
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "red"
