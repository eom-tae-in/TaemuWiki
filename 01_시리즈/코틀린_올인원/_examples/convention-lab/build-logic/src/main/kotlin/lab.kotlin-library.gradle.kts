import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// region library
plugins {
    id("lab.kotlin-base")
    `java-library`
}

kotlin {
    explicitApi()                                 // 다른 모듈이 쓰는 코드라 public을 드러낸다
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}

java { targetCompatibility = JavaVersion.VERSION_17 }
// endregion
