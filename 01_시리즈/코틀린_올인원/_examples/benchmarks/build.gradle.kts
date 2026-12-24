// 벤치마크 예제 (40-08). 재는 데 오래 걸리므로 verifyAll은 컴파일만 확인한다.
// 실행: ./gradlew :benchmarks:benchmark
plugins {
    id("kai.benchmark")
}

// region setup
allOpen {
    annotation("org.openjdk.jmh.annotations.State")
}

benchmark {
    targets { register("main") }
}
// endregion

dependencies {
    implementation(libs.kotlinx.benchmark.runtime)
}
