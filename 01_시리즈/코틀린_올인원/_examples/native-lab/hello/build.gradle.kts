plugins {
    kotlin("multiplatform")
}

kotlin {
    jvm() // 켜지는 시간을 견주려고 둔다
    // region target
    macosArm64 {
        binaries.executable { entryPoint = "main" }
    }
    // endregion
}
