// 노트: 60-02.
// region build
plugins {
    alias(libs.plugins.jvm)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.ui)
}

compose.desktop {
    application { mainClass = "MainKt" }
}
// endregion

// region origin
tasks.register("origin") {
    val artifacts = configurations.named("runtimeClasspath").map { it.incoming.artifacts.artifacts }
    doLast {
        artifacts.get()
            .filter { "compose" in "${it.id.componentIdentifier}" || "skiko" in it.file.name }
            .sortedByDescending { it.file.length() }
            .take(8)
            .forEach { println("${it.id.componentIdentifier} ${it.file.length() / 1024}KB") }
    }
}
// endregion

// region interop
tasks.register<JavaExec>("interop") {
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "InteropKt"
    jvmArgs("-Dapple.awt.UIElement=true")
}
// endregion
