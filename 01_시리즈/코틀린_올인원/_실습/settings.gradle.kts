// 실습 빌드 — 학습자는 실습 모듈의 테스트를, CI는 verifyExercises를 실행해요. (시리즈 폴더에서 실행)
//   _examples/gradlew -p _실습 :12-functions:test        (학습자: 내 풀이 확인)
//   _examples/gradlew -p _실습 verifyExercises           (CI: 스텁이 테스트와 함께 컴파일되는지 + 정답이 통과하는지)
// 예제 빌드와 같은 컨벤션 플러그인·버전 카탈로그를 써요.

pluginManagement {
    includeBuild("../_examples/build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google { content { includeGroupAndSubgroups("androidx") } } // 00-offline-todo의 Room과 Compose
    }
    versionCatalogs {
        create("libs") {
            from(files("../_examples/gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "kai-exercises"

// 실습 = exercises/<이름>(src/main/kotlin이 있는 폴더), 정답 = solutions/<같은 이름>
// 프로젝트 경로는 :<이름>(실습)과 :solutions:<이름>(정답)이에요.
val exerciseNames = rootDir.resolve("exercises").listFiles().orEmpty()
    .filter { it.resolve("src/main/kotlin").isDirectory }
    .map { it.name }
    .sorted()

include(":solutions")
project(":solutions").projectDir = rootDir.resolve("solutions")

exerciseNames.forEach { name ->
    include(":$name")
    project(":$name").projectDir = rootDir.resolve("exercises/$name")
    include(":solutions:$name")
    project(":solutions:$name").projectDir = rootDir.resolve("solutions/$name")
}
