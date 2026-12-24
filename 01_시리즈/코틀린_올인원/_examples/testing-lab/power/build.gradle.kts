import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

// region power
plugins { kotlin("plugin.power-assert") }

@OptIn(ExperimentalKotlinGradlePluginApi::class)
powerAssert {
    functions = listOf(
        "kotlin.assert",
        "kotlin.test.assertTrue",
        "kotlin.test.assertEquals",
        "cafe.Findings.check",
    )
}
// endregion

dependencies { testImplementation(kotlin("test")) }

tasks.test { useJUnitPlatform() }
