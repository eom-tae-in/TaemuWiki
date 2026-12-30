import org.jetbrains.kotlin.gradle.swiftexport.ExperimentalSwiftExportDsl

plugins {
    kotlin("multiplatform")
}

kotlin {
    // region framework
    listOf(macosArm64(), iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework { baseName = "CafeKit" }
    }
    // endregion

    // region swift-export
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
    // endregion

    sourceSets {
        commonMain.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0") }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
