// 그 밖의 공식 라이브러리 예제 (38 파트): kotlinx-io, atomicfu, 영속 컬렉션, kotlinx.html
plugins {
    id("kai.kmp-core")
    id("kai.atomicfu")
}

kotlin {
    // region dependencies
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.io.core)
            implementation(libs.kotlinx.collections.immutable)
            implementation(libs.kotlinx.html)
        }
    }
    // endregion
}
