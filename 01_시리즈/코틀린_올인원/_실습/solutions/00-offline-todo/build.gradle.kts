// 정답 모듈: 같은 이름의 실습 폴더에 있는 테스트를 정답 코드로 실행해요 (kai.exercise-solution).
plugins {
    id("kai.exercise-solution")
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
