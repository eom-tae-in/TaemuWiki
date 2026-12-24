import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

// region plugins
plugins {
    id("org.jetbrains.dokka")
    `maven-publish`
    signing
}

group = "com.example.bangeum"
version = "1.2.0"
// endregion

// region explicit
kotlin {
    explicitApi()
}
// endregion

// region consumers
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17                // 자바 17부터
        freeCompilerArgs.add("-Xjdk-release=17")    // 17에 없는 함수는 막기
        languageVersion = KotlinVersion.KOTLIN_2_4  // 2.3 컴파일러도 읽기
        apiVersion = KotlinVersion.KOTLIN_2_4       // 표준 함수도 2.4까지
    }
    coreLibrariesVersion = "2.4.0"                  // 딸려 갈 stdlib
}

tasks.withType<JavaCompile>().configureEach { options.release = 17 }
// endregion

// region abi
kotlin {
    @OptIn(ExperimentalAbiValidation::class)
    abiValidation {
        filters {
            exclude { annotatedWith.add("bangeum.ExperimentalAgoApi") }
        }
    }
}
// endregion

// region docs
dokka {
    dokkaPublications.html { failOnWarning = true }
    dokkaSourceSets.main {
        includes.from("packages.md")
        samples.from("src/test/kotlin")
        reportUndocumented = true
    }
}
// endregion

// region guide
tasks.test {
    systemProperty("library.version", version)
    inputs.files("start-here.md", "changes.md")
}
// endregion

// 표준 라이브러리 문서의 주소 목록을 내려받지 않는다. 인터넷이 끊겨도 결과가 같다
dokka { dokkaPublications.configureEach { offlineMode = true } }

// region jars
java { withSourcesJar() }

val javadocJar = tasks.register<Jar>("javadocJar") {
    archiveClassifier = "javadoc"
    from(tasks.dokkaGeneratePublicationHtml)
}
// endregion

// region publication
publishing {
    publications.register<MavenPublication>("maven") {
        from(components["java"])
        artifact(javadocJar)
        pom {
            name = "bangeum"
            description = "지난 시간을 '3분 전'처럼 읽는 말로 바꿔요."
            url = "https://example.com/bangeum"
            licenses {
                license {
                    name = "The Apache License, Version 2.0"
                    url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                }
            }
            // endregion
            // region people
            developers {
                developer {
                    name = "콩다방 개발팀"
                    email = "dev@example.com"
                    organization = "콩다방"
                    organizationUrl = "https://example.com"
                }
            }
            scm {
                url = "https://example.com/bangeum/source"
                connection = "scm:git:https://example.com/source"
                developerConnection = "scm:git:https://example.com/source"
            }
            // endregion
        }
    }
    // region repository
    repositories {
        maven(layout.buildDirectory.dir("repo")) { name = "practice" }
    }
    // endregion
}

// region signing
signing {
    isRequired = providers.gradleProperty("release").isPresent
    sign(publishing.publications["maven"])
}
// endregion
