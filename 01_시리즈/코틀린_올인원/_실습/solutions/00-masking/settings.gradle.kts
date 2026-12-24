// 과제 "라이브러리 게시 리허설"의 정답. 채점하는 두 모듈은 과제 폴더의 것을 그대로 쓴다.
// 시리즈 폴더에서: _examples/gradlew -p _실습/solutions/00-masking check
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "masking-solution"

include("masking", "processor", "plugin")
listOf("cafe", "rehearsal").forEach { name ->
    include(name)
    project(":$name").projectDir = rootDir.resolve("../../exercises/00-masking/$name")
}
