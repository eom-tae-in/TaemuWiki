plugins {
    kotlin("jvm")
    id("dev.detekt")
}

// region warnings
kotlin {
    compilerOptions {
        extraWarnings = true
        allWarningsAsErrors = providers.gradleProperty("strict").isPresent
    }
}
// endregion

// region detekt
detekt {
    buildUponDefaultConfig = true
    config.setFrom("detekt.yml")
    if (!providers.gradleProperty("all").isPresent) baseline = file("baseline.xml")
}

tasks.check { dependsOn(tasks.detektMain) }
// endregion
