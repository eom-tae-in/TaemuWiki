plugins {
    java
    jacoco
    kotlin("jvm") version "2.3.21"
    id("info.solidsoft.pitest") version "1.19.0"
}

kotlin { jvmToolchain(21) }
repositories { mavenCentral() }

// 1부부터 쓴 요금 코드와 테스트를 그대로 가져와요
sourceSets["main"].java.srcDir("../unit/fee-lab/src/main/java")
sourceSets["test"].java.srcDirs("../unit/fee-lab/src/test/java", "../unit/study-lab/tool/src/main/java")

val jacocoCli: Configuration by configurations.creating
dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.junit.platform:junit-platform-launcher")
    testImplementation("net.jqwik:jqwik:1.10.2")
    jacocoCli("org.jacoco:org.jacoco.cli:0.8.16:nodeps")
    jacocoCli("org.jacoco:org.jacoco.agent:0.8.16:runtime")
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.compilerArgs.add("-parameters") }
jacoco { toolVersion = "0.8.16" }

val by = (findProperty("by") ?: "BUNDLE").toString()
val least = (findProperty("min") ?: "0.80").toString()
// #region gate
tasks.test {
    useJUnitPlatform()
    filter { includeTestsMatching("study.*") }          // 일부러 실패하는 실습은 빼요
}
tasks.jacocoTestReport { dependsOn(tasks.test); reports { csv.required = true } }
tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.jacocoTestReport)
    violationRules {
        rule {
            element = by                                // BUNDLE: 전체 한 덩어리, CLASS: 클래스마다
            limit { counter = "BRANCH"; minimum = least.toBigDecimal() }
        }
    }
}
// #endregion
// 연습문제 답은 세지 않아요. -Ponly=study를 붙이면 요금 코드만 세요. 분모가 바뀌면 같은 테스트의 비율도 바뀌어요
val counted = sourceSets["main"].output.asFileTree.matching {
    exclude("quality/answers/**")
    if (project.hasProperty("only")) include("${project.property("only")}/**")
}
tasks.withType<JacocoReportBase>().configureEach { classDirectories.setFrom(counted) }

// #region pitest
pitest {
    pitestVersion = "1.31.1"
    junit5PluginVersion = "1.2.3"
    targetClasses = listOf((findProperty("code") ?: "study.FeePolicy").toString())
    targetTests = listOf((findProperty("tests") ?: "study.FeePolicyTest").toString())
    outputFormats = listOf("CSV")
    timestampedReports = false
}
// #endregion

tasks.register("showPath") {
    dependsOn("testClasses")
    val path = sourceSets["test"].runtimeClasspath
    val tools: FileCollection = jacocoCli
    val out = layout.buildDirectory.dir(".")
    outputs.upToDateWhen { false }
    doLast {
        out.get().file("show.path").asFile.writeText(path.files.joinToString(":"))
        // jqwik은 32장에서만 켜요
        out.get().file("plain.path").asFile.writeText(path.files.filter { "jqwik" !in it.name }.joinToString(":"))
        out.get().file("jacoco.path").asFile.writeText(tools.files.joinToString("\n"))
    }
}
