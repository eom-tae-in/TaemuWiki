subprojects {
    apply(plugin = "java-library")

    repositories { mavenCentral() }

    extensions.configure<JavaPluginExtension> {
        toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
    }

    dependencies {
        // 버전은 여기 한 곳에서만 고정해요
        "api"(platform("org.junit:junit-bom:6.0.3"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testImplementation"("org.assertj:assertj-core:3.27.7")
        "testImplementation"("org.mockito:mockito-junit-jupiter:5.23.0")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}

// show 스크립트가 쓰는 클래스 경로를 파일로 적어 둬요
tasks.register("showPath") {
    val parts = listOf(":core", ":broken", ":coroutine").map { project(it) }
    dependsOn(parts.map { "${it.path}:testClasses" }, ":tool:jar", ":core:jar")
    val out = layout.buildDirectory.file("show.path")
    outputs.upToDateWhen { false }   // 의존성이 바뀌면 경로도 바뀌니 늘 새로 적어요
    doLast {
        val files = parts.flatMap { it.extensions.getByType<SourceSetContainer>()["test"].runtimeClasspath.files }
        out.get().asFile.apply { parentFile.mkdirs() }.writeText(files.distinct().joinToString(":"))
    }
}
