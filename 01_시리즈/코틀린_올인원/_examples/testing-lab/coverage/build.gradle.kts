import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

// region kover
plugins { id("org.jetbrains.kotlinx.kover") }

kover {
    reports {
        verify {
            rule("갈림길의 절반은 지나가요") {
                minBound(50, CoverageUnit.BRANCH)
            }
        }
    }
}
// endregion

dependencies { testImplementation(kotlin("test")) }

tasks.test { useJUnitPlatform() }
