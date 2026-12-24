plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("multiplatform") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
}

subprojects {
    layout.buildDirectory = rootDir.resolve("build/$name") // 과제 폴더에 결과를 남기지 않는다
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
