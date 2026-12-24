import org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation

plugins {
    kotlin("jvm")
    id("org.jetbrains.dokka")
}

// region abi
kotlin {
    explicitApi()
    @OptIn(ExperimentalAbiValidation::class)
    abiValidation()
}
// endregion

dependencies { testImplementation(kotlin("test")) }

// region dokka
dokka {
    dokkaPublications.html { failOnWarning = true }
    dokkaSourceSets.main {
        includes.from("Module.md")
        samples.from("src/test/kotlin")
        reportUndocumented = true
    }
}
// endregion

// 표준 라이브러리 문서의 주소 목록을 내려받지 않는다. 인터넷이 끊겨도 결과가 같다
dokka { dokkaPublications.configureEach { offlineMode = true } }

// region gate
tasks.check { dependsOn(tasks.dokkaGenerate) }
// endregion
