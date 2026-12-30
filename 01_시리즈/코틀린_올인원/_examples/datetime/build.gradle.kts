// kotlinx-datetime 예제 (37 파트). 시간대 자료를 함께 담아서 어느 컴퓨터에서 돌려도 결과가 같아요.
plugins {
    id("kai.kmp-core")
    id("kai.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.datetime.zoneinfo)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
