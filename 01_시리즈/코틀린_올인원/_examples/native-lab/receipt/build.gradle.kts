import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType.RELEASE
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    kotlin("multiplatform")
}

kotlin {
    // region binaries
    macosArm64 {
        binaries {
            executable { entryPoint = "main" }
            sharedLib { baseName = "receipt" }
            staticLib { baseName = "receipt" }
            framework { baseName = "Receipt" }
        }
    }
    // endregion
    // region small
    macosArm64().binaries.executable("small", listOf(RELEASE)) {
        entryPoint = "main"
        binaryOption("smallBinary", "true")
    }
    // endregion
    // region xcframework
    val bundle = XCFramework("ReceiptKit")
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "ReceiptKit"
            binaryOption("bundleId", "cafe.receipt")
            bundle.add(this)
        }
    }
    // endregion
}
