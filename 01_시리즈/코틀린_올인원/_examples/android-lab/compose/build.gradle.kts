// 노트: 59-05~59-11. Compose 런타임만 써서 글로 된 화면을 그린다.
plugins {
    kotlin("plugin.compose")
}

// region report
composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose-report")
}
// endregion

dependencies {
    api(project(":screen"))
    api("androidx.compose.runtime:runtime:1.13.1")
    api("androidx.compose.runtime:runtime-saveable:1.13.1")
    api("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
}
