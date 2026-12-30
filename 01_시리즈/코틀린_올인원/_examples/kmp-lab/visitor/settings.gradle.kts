// 노트: 45-05. stamps를 소스가 아니라 게시된 파일로 받아 쓰는 손님 프로젝트.
// 실행: ./record.sh
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    plugins {
        kotlin("multiplatform") version providers.gradleProperty("kotlinVersion").getOrElse("2.5.0")
    }
}

// region repository
dependencyResolutionManagement {
    repositories {
        maven("../stamps/build/repo") { content { includeGroup("com.example.stamps") } }
        mavenCentral()
    }
}
// endregion

rootProject.name = "visitor"
