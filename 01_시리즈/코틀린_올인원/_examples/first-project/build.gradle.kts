// region plugins
plugins {
    kotlin("jvm") version "2.4.21" // 코틀린 코드를 JVM용으로 컴파일하는 플러그인과 그 버전
    application                    // run 태스크를 더하는 Gradle 기본 플러그인
}
// endregion

// region dependencies
repositories {
    mavenCentral() // 라이브러리를 내려받을 곳
}

dependencies {
    testImplementation(kotlin("test")) // 테스트 코드에서만 쓰는 라이브러리
}
// endregion

// region settings
kotlin {
    jvmToolchain(21) // 컴파일과 실행에 쓸 JDK 버전
}

application {
    mainClass = "MainKt" // run이 시작할 main 함수가 들어 있는 클래스
}

tasks.test {
    useJUnitPlatform() // 테스트를 JUnit 5 이상의 방식으로 실행
}
// endregion
