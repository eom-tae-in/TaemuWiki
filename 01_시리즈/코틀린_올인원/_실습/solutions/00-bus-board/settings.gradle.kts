// 과제 "어디서나 버스 안내판"의 정답. 채점과 demo는 과제 폴더의 것을 그대로 쓴다.
// 시리즈 폴더에서: _examples/gradlew -p _실습/solutions/00-bus-board check
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "bus-board-solution"

include("shared")
listOf("grader", "demo").forEach { name ->
    include(name)
    project(":$name").projectDir = rootDir.resolve("../../exercises/00-bus-board/$name")
}
