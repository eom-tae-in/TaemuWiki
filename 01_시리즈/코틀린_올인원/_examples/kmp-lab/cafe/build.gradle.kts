// region root
plugins {
    alias(libs.plugins.multiplatform) apply false
    alias(libs.plugins.jvm) apply false
}
// endregion

subprojects {
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}

// region classpath
tasks.register("appFiles") {
    val apps = listOf("server", "desktopApp").associateWith {
        project(":$it").configurations.named("runtimeClasspath").map { files -> files.files }
    }
    doLast {
        apps.forEach { (name, files) ->
            val jars = files.get().filter { it.exists() }
            println("$name ${jars.size}개 ${jars.sumOf { it.length() } / 1024}KB")
        }
    }
}
// endregion
