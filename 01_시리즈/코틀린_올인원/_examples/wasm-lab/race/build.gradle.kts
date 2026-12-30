plugins { kotlin("multiplatform") }

kotlin {
    jvmToolchain(21)
    jvm()
    js {
        nodejs {
            // 테스트 하나를 2초 넘게 기다리지 않는 것이 기본값이다. 이 테스트는 일부러 오래 걸리는 계산을 한다
            testTask { useMocha { timeout = "60s" } }
        }
        useEsModules()
        compilerOptions { target = "es2020" }
        binaries.executable()
    }
    wasmJs {
        nodejs()
        binaries.executable()
    }
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
