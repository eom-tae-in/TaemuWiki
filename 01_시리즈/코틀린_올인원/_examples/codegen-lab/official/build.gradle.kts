import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

// region official
plugins {
    kotlin("plugin.allopen")
    kotlin("plugin.noarg")
    kotlin("plugin.sam.with.receiver")
    kotlin("plugin.power-assert")
    kotlin("plugin.lombok")
}

allOpen { annotation("cafe.Extendable") }
noArg { annotation("cafe.Loadable") }
samWithReceiver { annotation("cafe.WithReceiver") }
// endregion

// region power-assert
@OptIn(ExperimentalKotlinGradlePluginApi::class)
powerAssert { functions = listOf("kotlin.test.assertTrue") }
// endregion

dependencies {
    compileOnly("org.projectlombok:lombok:1.18.42")
    annotationProcessor("org.projectlombok:lombok:1.18.42")
}
