plugins {
    kotlin("multiplatform")
}

// region targets
kotlin {
    val computers = listOf(macosArm64(), linuxArm64(), linuxX64(), mingwX64())
    computers.forEach { it.binaries.executable { entryPoint = "main" } }
}
// endregion
