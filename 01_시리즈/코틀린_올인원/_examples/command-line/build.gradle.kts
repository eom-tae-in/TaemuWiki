// 명령줄 예제(08-04, 08-05). 배포판의 kotlinc와 같은 진입점을 Maven Central의 JAR로 실행해, 노트에 적은 명령의 결과를 테스트한다.
plugins {
    id("kai.jvm")
}

val kotlinVersion = libs.versions.kotlin.get()
val compilerDistribution: Configuration = configurations.create("compilerDistribution") {
    isCanBeConsumed = false
    // 배포판에는 embeddable 판이 없다. 함께 두면 같은 이름의 클래스가 부딪친다
    exclude(module = "kotlin-scripting-compiler-embeddable")
    exclude(module = "kotlin-scripting-compiler-impl-embeddable")
}

dependencies {
    compilerDistribution("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion")
    compilerDistribution("org.jetbrains.kotlin:kotlin-scripting-compiler:$kotlinVersion")
    compilerDistribution("org.jetbrains.kotlin:kotlin-main-kts:$kotlinVersion")
    compilerDistribution("org.jetbrains.kotlin:kotlin-reflect:$kotlinVersion")
    testImplementation("org.jetbrains.kotlin:kotlin-scripting-jvm:$kotlinVersion")
}

/** 배포판처럼 lib/ 아래에 버전 없는 이름으로 JAR를 모은다. 컴파일러가 이 이름으로 표준 라이브러리를 찾는다. */
val assembleKotlinHome = tasks.register<Sync>("assembleKotlinHome") {
    from(compilerDistribution) {
        rename { it.replace("-$kotlinVersion.jar", ".jar") }
    }
    into(layout.buildDirectory.dir("kotlin-home/lib"))
}

tasks.test {
    dependsOn(assembleKotlinHome)
    inputs.dir("src/programs")
    inputs.dir("src/scripts")
    systemProperty("kotlin.home.dir", layout.buildDirectory.dir("kotlin-home").get().asFile.absolutePath)
    systemProperty("examples.dir", projectDir.resolve("src").absolutePath)
    // 테스트마다 컴파일러를 새 프로세스로 띄우므로 동시에 실행한다. 작업 폴더는 테스트마다 따로 만든다
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "fixed")
    systemProperty("junit.jupiter.execution.parallel.config.fixed.parallelism", "4")
}
