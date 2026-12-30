// kotlinx.serialization 예제 (36 파트). 플러그인이 만든 코드를 쓰므로 JVM과 JS에서 똑같이 돌아요.
plugins {
    id("kai.kmp-core")
    id("kai.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.serialization.cbor)
            implementation(libs.kotlinx.serialization.protobuf)
            implementation(libs.kotlinx.serialization.properties)
        }
        jvmMain.dependencies {
            implementation(libs.kotlinx.serialization.hocon)
        }
        jvmTest.dependencies {
            implementation(libs.gson)   // 리플렉션으로 만드는 라이브러리와 견주기 (36-01)
        }
    }
}
