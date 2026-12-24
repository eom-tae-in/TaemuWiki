plugins { java }

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }
repositories { mavenCentral() }

sourceSets["main"].java.srcDir("../unit/fee-lab/src/main/java")          // 1부의 요금 코드

// #region source
val integration: SourceSet = sourceSets.create("integrationTest") {
    compileClasspath += sourceSets["main"].output
    runtimeClasspath += sourceSets["main"].output
}
configurations[integration.implementationConfigurationName].extendsFrom(configurations.testImplementation.get())
configurations[integration.runtimeOnlyConfigurationName].extendsFrom(configurations.testRuntimeOnly.get())
// #endregion

dependencies {
    runtimeOnly("com.h2database:h2:2.4.240")
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    "integrationTestImplementation"(platform("org.testcontainers:testcontainers-bom:2.0.5"))
    "integrationTestImplementation"("org.testcontainers:testcontainers-mysql")
    "integrationTestImplementation"("org.testcontainers:testcontainers-junit-jupiter")
    "integrationTestRuntimeOnly"("com.mysql:mysql-connector-j:9.5.0")
    "integrationTestRuntimeOnly"("org.slf4j:slf4j-nop:2.0.17")
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }

// #region tasks
val integrationTest = tasks.register<Test>("integrationTest") {
    testClassesDirs = integration.output.classesDirs
    classpath = integration.runtimeClasspath
    shouldRunAfter(tasks.test)
}
tasks.withType<Test>().configureEach { useJUnitPlatform() }

val checkRequired = tasks.register<JavaExec>("checkRequired") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "gate.CheckRequired"
    args("required-tests.txt",
        "build/test-results/test", "build/test-results/integrationTest")
    mustRunAfter(tasks.test, integrationTest)
}
// #endregion

// 빼먹는 실수를 하나씩 켜 보는 스위치예요. 보통은 아무것도 켜지 않아요
val mistake = findProperty("mistake")
val guard = hasProperty("guard")
// #region check
tasks.check {
    if (mistake != "연결") dependsOn(integrationTest)       // 이 줄을 잊으면 check는 DB 테스트를 몰라요
    if (guard) dependsOn(checkRequired)                     // 필수 목록을 확인하는 문
}
// #endregion
if (mistake == "태그") integrationTest { useJUnitPlatform { includeTags("databse") } }              // database를 잘못 적었어요
if (mistake == "필터") integrationTest { filter { excludeTestsMatching("*D05*") } }
