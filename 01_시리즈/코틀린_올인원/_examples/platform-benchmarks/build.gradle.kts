// 여러 플랫폼에서 재는 벤치마크 (38-05). 재는 데 오래 걸리므로 verifyAll은 컴파일만 확인한다.
// 실행: ./gradlew :platform-benchmarks:quickBenchmark
plugins {
    id("kai.kmp-benchmark")
}

// region setup
kotlin {
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }

    sourceSets.commonMain.dependencies {
        implementation(libs.kotlinx.benchmark.runtime)
        implementation(libs.kotlinx.collections.immutable)
    }
}

allOpen {
    annotation("org.openjdk.jmh.annotations.State")
}
// endregion

benchmark {
    // region targets
    targets {
        register("jvm")
        register("js")
        register("wasmJs")
    }
    // endregion
    // region profiles
    configurations {
        named("main") {
            warmups = 5
            iterations = 5
            iterationTime = 500
            iterationTimeUnit = "ms"
        }
        register("quick") {
            include("PlaylistBenchmark")
            param("size", "1000")
            warmups = 3
            iterations = 3
            iterationTime = 300
            iterationTimeUnit = "ms"
        }
    }
    // endregion
}
