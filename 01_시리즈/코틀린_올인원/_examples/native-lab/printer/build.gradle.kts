plugins { kotlin("multiplatform") }

// 44-03의 공통 코드와 테스트를 그대로 가져와 네이티브의 actual만 더한다
val shared = "../../kmp-lab/printer/src"

kotlin {
    macosArm64 { binaries.executable() }
    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }
    sourceSets {
        commonMain { kotlin.srcDir("$shared/commonMain/kotlin") }
        commonTest {
            kotlin.srcDir("$shared/commonTest/kotlin")
            dependencies { implementation(kotlin("test")) }
        }
    }
}
