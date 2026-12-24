plugins { application }

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("io.micrometer:micrometer-core:1.18.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
}

val agent = configurations.create("agent")
dependencies { agent("org.jetbrains.kotlinx:kotlinx-coroutines-debug:1.11.0") }

application { mainClass = "ops.StuckShopKt" }

tasks.named<JavaExec>("run") {
    val jars = agent.incoming.files
    jvmArgumentProviders += CommandLineArgumentProvider {
        listOf("-javaagent:${jars.first { it.name.startsWith("kotlinx-coroutines-debug") }}", "-Dkotlinx.coroutines.debug=on")
    }
}
