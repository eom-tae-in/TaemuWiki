import org.jetbrains.kotlin.gradle.swiftexport.ExperimentalSwiftExportDsl

plugins {
    kotlin("multiplatform")
}

kotlin {
    // region targets
    jvm { mainRun { mainClass = "cafe.MainKt" } }
    iosArm64()
    iosSimulatorArm64()
    macosArm64()
    // endregion

    export {
        @OptIn(ExperimentalSwiftExportDsl::class)
        swift {
            moduleName = "Cafe"
            rootPackage = "cafe"
            swiftPackageIntegration {
                outputDirectory.set(layout.buildDirectory.dir("SwiftPackage"))
            }
        }
    }

    sourceSets {
        commonMain.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0") }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
