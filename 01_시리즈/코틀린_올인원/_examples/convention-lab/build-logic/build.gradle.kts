// region build
plugins {
    `kotlin-dsl`                                  // .gradle.kts 파일을 플러그인으로 만들어 준다
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)     // 버전은 여기 한 곳에서만 정한다
}
// endregion
