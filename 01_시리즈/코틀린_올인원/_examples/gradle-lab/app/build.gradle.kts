// region plugins
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}
// endregion

// region dependencies
dependencies {
    implementation(project(":planner"))
    implementation(platform(libs.coroutines.bom))   // 버전 목록만 가져온다
    implementation(libs.coroutines.core)            // 버전을 적지 않는다
    runtimeOnly(libs.slf4j.jdk14)                   // 실행할 때만 필요하다
}
// endregion

kotlin { jvmToolchain(21) }

application { mainClass = "lab.app.MainKt" }

// region task
val buildInfo = tasks.register("buildInfo") {
    val outputFile = layout.buildDirectory.file("build-info.txt")
    val versionText = provider { "이름=${project.name}" }
    inputs.property("version", versionText)
    outputs.file(outputFile)
    doLast { outputFile.get().asFile.writeText(versionText.get()) }
}

tasks.jar { from(buildInfo) }
// endregion
