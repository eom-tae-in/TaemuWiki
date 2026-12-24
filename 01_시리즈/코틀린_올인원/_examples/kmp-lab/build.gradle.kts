plugins {
    kotlin("multiplatform") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
}

// region tree
tasks.register("sourceSetTree") {
    val lines = provider {
        val kotlin = project(":till").extensions.getByType<org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension>()
        kotlin.targets.flatMap { target ->
            target.compilations.map { part ->
                "${target.name}/${part.name}: " + part.allKotlinSourceSets.joinToString { it.name }
            }
        }
    }
    doLast { lines.get().forEach(::println) }
}
// endregion
