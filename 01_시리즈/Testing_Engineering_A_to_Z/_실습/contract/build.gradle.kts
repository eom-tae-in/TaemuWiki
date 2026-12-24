plugins { java }

repositories { mavenCentral() }
java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }

// 자물쇠 코드는 unit/study-lab의 것을, 결과를 짧게 보여주는 실행기도 그곳의 것을 함께 써요
sourceSets["main"].java.srcDir("../unit/study-lab/core/src/main/java")
sourceSets["test"].java.srcDir("../unit/study-lab/tool/src/main/java")

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.junit.platform:junit-platform-launcher")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.wiremock:wiremock-standalone:3.13.3")          // 로컬 HTTP 스텁
    testImplementation("au.com.dius.pact.consumer:junit5:4.7.7")           // 쓰는 쪽의 계약
    testImplementation("au.com.dius.pact.provider:junit5:4.7.7")           // 주는 쪽의 검증
    testImplementation("org.openapitools.openapidiff:openapi-diff-core:2.1.8")
    testImplementation("tools.jackson.core:jackson-databind:3.1.8")       // 스프링 부트 4.1이 쓰는 Jackson 3
    testImplementation("com.jayway.jsonpath:json-path:2.10.0")
    testRuntimeOnly("org.slf4j:slf4j-nop:2.0.20")
}

tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.compilerArgs.add("-parameters") }
tasks.test { useJUnitPlatform() }

tasks.register("showPath") {
    dependsOn("testClasses")
    val path = sourceSets["test"].runtimeClasspath
    val out = layout.buildDirectory.file("show.path")
    outputs.upToDateWhen { false }
    doLast { out.get().asFile.apply { parentFile.mkdirs() }.writeText(path.files.joinToString(":")) }
}
