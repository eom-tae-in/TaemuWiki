import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
    kotlin("multiplatform")
    `maven-publish`
}

group = "com.example.masking"
version = "1.1.0"

// region kotlin
kotlin {
    explicitApi()
    jvmToolchain(21)
    jvm { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }
    js { nodejs() }

    @OptIn(ExperimentalAbiValidation::class)
    abiValidation()
}
// endregion

// region publishing
publishing {
    repositories {
        maven(layout.buildDirectory.dir("repo")) { name = "practice" }
    }
    publications.withType<MavenPublication>().configureEach {
        pom {
            name = "masking"
            description = "개인 정보를 글자로 적을 때 가려요."
            url = "https://example.com/masking"
            licenses {
                license {
                    name = "The Apache License, Version 2.0"
                    url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                }
            }
            developers {
                developer { name = "콩다방 개발팀" }
            }
            scm { url = "https://example.com/masking/source" }
        }
    }
}
// endregion
