// 노트: 59-11, 59-15. ViewModel이 화면 상태를 만들고 Compose 화면이 그리는 작은 앱.
plugins {
    kotlin("plugin.compose")
}

dependencies {
    implementation(project(":compose"))
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.11.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("app.cash.turbine:turbine:1.2.1")
}
