// 실습 모듈: src/main의 TODO()를 채우고, 시리즈 폴더에서 _examples/gradlew -p _실습 :00-offline-todo:test 로 확인해요.
// 안드로이드 라이브러리 가운데 JVM에서도 도는 것만 써서, SDK와 에뮬레이터가 없어도 돼요.
plugins {
    id("kai.jvm")
    kotlin("plugin.compose") version "2.5.0"
    id("com.google.devtools.ksp") version "2.3.16"
}

dependencies {
    implementation("androidx.room3:room3-runtime:3.0.3")
    implementation("androidx.sqlite:sqlite-bundled:2.7.1")
    ksp("androidx.room3:room3-compiler:3.0.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.11.1")
    implementation("androidx.compose.runtime:runtime:1.13.1")
    implementation("androidx.compose.runtime:runtime-saveable:1.13.1")
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
