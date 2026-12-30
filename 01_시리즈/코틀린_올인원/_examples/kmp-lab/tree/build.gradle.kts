plugins {
    kotlin("multiplatform") version "2.5.0"
}

// region targets
kotlin {
    jvm()
    js { nodejs() }
    wasmJs { nodejs() }
    iosArm64()
    iosSimulatorArm64()
    macosArm64()
    linuxX64()
}
// endregion

tasks.register("sourceSetTree") {
    val edges = kotlin.sourceSets.map { set -> "${set.name} <- ${set.dependsOn.joinToString { it.name }}".trim() }
    val parts = kotlin.targets.flatMap { target ->
        target.compilations.map { part -> "${target.name}/${part.name}: ${part.allKotlinSourceSets.joinToString { it.name }}" }
    }
    doLast {
        println("## dependsOn")
        edges.sorted().forEach(::println)
        println("## compilations")
        parts.forEach(::println)
    }
}
