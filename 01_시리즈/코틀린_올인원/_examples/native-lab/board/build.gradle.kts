import org.jetbrains.kotlin.gradle.swiftexport.ExperimentalSwiftExportDsl

plugins {
    kotlin("multiplatform")
}

kotlin {
    // region ios
    iosArm64()
    iosSimulatorArm64()

    export {
        @OptIn(ExperimentalSwiftExportDsl::class)
        swift {
            moduleName = "Cafe"
            rootPackage = "cafe"
            xcodeIntegration { }
        }
    }
    // endregion
    macosArm64() // 시뮬레이터가 없는 맥에서도 돌려 보려고 둔다

    sourceSets {
        commonMain.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0") }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
